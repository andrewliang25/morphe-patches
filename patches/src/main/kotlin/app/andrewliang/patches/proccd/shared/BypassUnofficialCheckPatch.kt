package app.andrewliang.patches.proccd.shared

import app.andrewliang.patches.shared.Constants.COMPATIBILITY_PROCCD
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import java.io.File

// The native dex check. `sg::checkDex(...)` in libVAV.so hashes the dex files and compares the hash.
// Any patch that edits the dex changes the hash, so checkDex reports a mismatch, `safeguard_run`
// shows an "unofficial version" dialog and the app exits. This fires on both a re-signed install and
// a Root Mount (module) install, because both change the dex.
private const val CHECK_DEX_LIB = "libVAV.so"

// Exact mangled name of `sg::checkDex(std::map<string,string>, ReportBean*)`, identical in both ABIs.
// Re-dump it from .dynstr on a version bump.
private const val CHECK_DEX_SYMBOL =
    "_ZN2sg8checkDexEPNSt6__ndk13mapINS0_12basic_stringIcNS0_11char_traitsIcEENS0_9allocatorIcEEEES7_" +
        "NS0_4lessIS7_EENS5_INS0_4pairIKS7_S7_EEEEEESF_P10ReportBean"

// PASS = 1 written to ReportBean+3. checkDex writes 1 there on a match and 0 on a mismatch; the
// stub writes 1 and returns at once. ReportBean* is the third argument (x2 on arm64, r2 on v7a).
// These bytes are NOT guarded by the prologue match, so re-check the slot and value on a version bump.

// AArch64: `mov w8, #1` + `strb w8, [x2, #3]` + `ret`.
private val AARCH64_PROLOGUE = byteArrayOf(
    0xff.toByte(), 0x83.toByte(), 0x03, 0xd1.toByte(),
    0xfb.toByte(), 0x43, 0x00, 0xf9.toByte(),
    0xfa.toByte(), 0x67, 0x09, 0xa9.toByte(),
)
private val AARCH64_STUB = byteArrayOf(
    0x28, 0x00, 0x80.toByte(), 0x52,
    0x48, 0x0c, 0x00, 0x39,
    0xc0.toByte(), 0x03, 0x5f, 0xd6.toByte(),
)

// ARM Thumb: `movs r0, #1` + `strb r0, [r2, #3]` + `bx lr`. The 6-byte stub ends inside the 4-byte
// `push.w` at the prologue's tail, but `bx lr` returns before those orphan bytes and nothing branches
// into them (verified), so it is safe.
private val ARM_PROLOGUE = byteArrayOf(0xf0.toByte(), 0xb5.toByte(), 0x03, 0xaf.toByte(), 0x2d, 0xe9.toByte())
private val ARM_STUB = byteArrayOf(0x01, 0x20, 0xd0.toByte(), 0x70, 0x70, 0x47)

/**
 * Stops the native dex check from exiting the app after the dex is patched.
 *
 * Overwrites the `checkDex` prologue in `libVAV.so` with a stub that writes a pass (1) to the
 * ReportBean and returns, for each shipped ABI. The dialog never shows. This is default on and ships
 * in the module build too, because `checkDex` reads the dex, which every dex patch edits, so it fails
 * on both a re-signed and a Root Mount install.
 */
@Suppress("unused")
val bypassUnofficialCheckPatch = resourcePatch(
    name = "Bypass unofficial check",
    description = "Stops the app from showing the \"unofficial version\" warning when its code is " +
        "patched. The check runs on both a re-signed install and a Root Mount (module) install.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PROCCD)

    execute {
        val libDir = get("lib", false)
        val abiDirs = libDir.listFiles()?.filter { it.isDirectory && File(it, CHECK_DEX_LIB).exists() }
            ?: throw PatchException("No lib/ directory in the APK")
        if (abiDirs.isEmpty()) {
            throw PatchException("No ABI ships $CHECK_DEX_LIB")
        }
        abiDirs.forEach {
            patchNativeSymbol(
                File(it, CHECK_DEX_LIB),
                CHECK_DEX_SYMBOL,
                prologues = mapOf(EM_AARCH64 to AARCH64_PROLOGUE, EM_ARM to ARM_PROLOGUE),
                stubs = mapOf(EM_AARCH64 to AARCH64_STUB, EM_ARM to ARM_STUB),
            )
        }
    }
}
