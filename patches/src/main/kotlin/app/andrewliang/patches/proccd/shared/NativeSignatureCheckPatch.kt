package app.andrewliang.patches.proccd.shared

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import java.io.File

// The native signature check. `checkSig(JNIEnv*)` in libArmArchNewEncrypt.so compares
// signatures[0].hashCode() against hardcoded hashes. On a re-signed APK it returns 0, so
// decryptPictureData gives back a 1-byte stub, every encrypted JSON config fails to load, the
// camera list is empty and App closes with Process.killProcess. The Java-only "Bypass signature
// check" does not cover this native path.
private const val SYMBOL = "_Z8checkSigP7_JNIEnv"
private const val LIB_NAME = "libArmArchNewEncrypt.so"

// ELF machine types. Each native stub is picked by machine, so one ABI never gets another's bytes.
internal const val EM_ARM = 40
internal const val EM_AARCH64 = 183

// Expected function prologue per machine, and the return-1 stub that replaces it. The stub is the
// same length, so the file size never changes. The prologue is checked first: a version bump that
// moves or rewrites the function fails loudly instead of corrupting the library.

// AArch64: `mov w0, #1` + `ret`.
private val AARCH64_STUB = byteArrayOf(0x20, 0x00, 0x80.toByte(), 0x52, 0xc0.toByte(), 0x03, 0x5f, 0xd6.toByte())
private val AARCH64_PROLOGUE = byteArrayOf(0xfd.toByte(), 0x7b, 0xbc.toByte(), 0xa9.toByte(), 0xf8.toByte(), 0x5f, 0x01, 0xa9.toByte())

// ARM Thumb: `movs r0, #1` + `bx lr`.
private val ARM_STUB = byteArrayOf(0x01, 0x20, 0x70, 0x47)
private val ARM_PROLOGUE = byteArrayOf(0xf0.toByte(), 0xb5.toByte(), 0x03, 0xaf.toByte(), 0x2d, 0xe9.toByte(), 0x00, 0x0f)

/**
 * Makes the native `checkSig` return 1 (a match) on every shipped ABI, so the encrypted configs
 * decrypt on a re-signed install. "Bypass signature check" depends on this, so a module build that
 * turns the parent off also skips this patch and keeps the original libraries.
 */
internal val nativeSignatureCheckPatch = resourcePatch {
    execute {
        val libDir = get("lib", false)
        val abiDirs = libDir.listFiles()?.filter { it.isDirectory && File(it, LIB_NAME).exists() }
            ?: throw PatchException("No lib/ directory in the APK")
        if (abiDirs.isEmpty()) {
            throw PatchException("No ABI ships $LIB_NAME")
        }
        abiDirs.forEach {
            patchNativeSymbol(
                File(it, LIB_NAME),
                SYMBOL,
                prologues = mapOf(EM_AARCH64 to AARCH64_PROLOGUE, EM_ARM to ARM_PROLOGUE),
                stubs = mapOf(EM_AARCH64 to AARCH64_STUB, EM_ARM to ARM_STUB),
            )
        }
    }
}

// Overwrite one exported function's prologue in one ELF with a same-length stub. Reads .dynsym and
// .dynstr for the symbol and PT_LOAD to map its virtual address to a file offset; handles 32-bit ARM
// and 64-bit AArch64, little-endian. The caller gives the expected prologue and the stub per machine
// (EM_ARM, EM_AARCH64); each stub must equal its prologue in length, so the file size never changes.
internal fun patchNativeSymbol(
    lib: File,
    symbol: String,
    prologues: Map<Int, ByteArray>,
    stubs: Map<Int, ByteArray>,
) {
    val d = lib.readBytes()
    if (d.size < 64 || d[0].toInt() != 0x7f || d[1].toInt() != 'E'.code ||
        d[2].toInt() != 'L'.code || d[3].toInt() != 'F'.code
    ) {
        throw PatchException("${lib.name} is not an ELF file")
    }
    val is64 = d[4].toInt() == 2
    if (d[5].toInt() != 1) {
        throw PatchException("${lib.name} is not little-endian")
    }

    fun u16(o: Int) = (d[o].toInt() and 0xff) or ((d[o + 1].toInt() and 0xff) shl 8)
    fun u32(o: Int) = (d[o].toLong() and 0xff) or ((d[o + 1].toLong() and 0xff) shl 8) or
        ((d[o + 2].toLong() and 0xff) shl 16) or ((d[o + 3].toLong() and 0xff) shl 24)
    fun u64(o: Int) = u32(o) or (u32(o + 4) shl 32)
    fun word(o: Int) = if (is64) u64(o) else u32(o)

    val machine = u16(18)
    val prologue = prologues[machine]
        ?: throw PatchException("${lib.name} has an unexpected machine type $machine")
    val stub = stubs[machine]
        ?: throw PatchException("${lib.name} has an unexpected machine type $machine")

    // Program headers: collect PT_LOAD (vaddr, offset, filesz) to turn a vaddr into a file offset.
    val phoff = word(if (is64) 0x20 else 0x1c).toInt()
    val phentsize = u16(if (is64) 0x36 else 0x2a)
    val phnum = u16(if (is64) 0x38 else 0x2c)
    data class Load(val vaddr: Long, val offset: Long, val filesz: Long)
    val loads = (0 until phnum).mapNotNull { i ->
        val o = phoff + i * phentsize
        if (u32(o) != 1L) return@mapNotNull null // PT_LOAD
        if (is64) Load(word(o + 16), word(o + 8), word(o + 32))
        else Load(word(o + 8), word(o + 4), word(o + 16))
    }
    fun vaddrToOffset(v: Long): Int {
        val load = loads.firstOrNull { v >= it.vaddr && v < it.vaddr + it.filesz }
            ?: throw PatchException("${lib.name}: vaddr ${v.toString(16)} is in no PT_LOAD segment")
        return (load.offset + (v - load.vaddr)).toInt()
    }

    // Section headers: find .dynsym (symbols) and .dynstr (their names).
    val shoff = word(if (is64) 0x28 else 0x20).toInt()
    val shentsize = u16(if (is64) 0x3a else 0x2e)
    val shnum = u16(if (is64) 0x3c else 0x30)
    val shstrndx = u16(if (is64) 0x3e else 0x32)
    fun shName(i: Int) = u32(shoff + i * shentsize).toInt()
    fun shOffset(i: Int) = word(shoff + i * shentsize + (if (is64) 24 else 16)).toInt()
    fun shSize(i: Int) = word(shoff + i * shentsize + (if (is64) 32 else 20)).toInt()
    fun shEntsize(i: Int) = word(shoff + i * shentsize + (if (is64) 56 else 36)).toInt()
    val shstrOff = shOffset(shstrndx)
    fun cString(base: Int, nameOff: Int): String {
        var e = base + nameOff
        while (d[e].toInt() != 0) e++
        return String(d, base + nameOff, e - (base + nameOff))
    }
    var dynsym = -1
    var dynstr = -1
    for (i in 0 until shnum) {
        when (cString(shstrOff, shName(i))) {
            ".dynsym" -> dynsym = i
            ".dynstr" -> dynstr = i
        }
    }
    if (dynsym < 0 || dynstr < 0) throw PatchException("${lib.name}: no .dynsym/.dynstr")

    // Walk the symbols for the target and read its value (the function address).
    val symOff = shOffset(dynsym)
    val symEnt = shEntsize(dynsym)
    val strOff = shOffset(dynstr)
    var value = -1L
    for (i in 0 until shSize(dynsym) / symEnt) {
        val o = symOff + i * symEnt
        val nameOff = u32(o).toInt()
        if (cString(strOff, nameOff) == symbol) {
            value = if (is64) word(o + 8) else word(o + 4)
            break
        }
    }
    if (value < 0) throw PatchException("${lib.name}: symbol $symbol not found")

    // Clear the Thumb bit (ARM marks a Thumb function with bit 0 set) and map to a file offset.
    val target = vaddrToOffset(value and 1L.inv())

    // Sanity check: a version bump that changes the prologue fails here, not on the device.
    prologue.forEachIndexed { k, b ->
        if (d[target + k] != b) {
            throw PatchException("${lib.name}: unexpected $symbol prologue, cannot patch safely")
        }
    }
    stub.copyInto(d, target)
    lib.writeBytes(d)
}
