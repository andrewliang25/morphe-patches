package app.andrewliang.patches.proccd.shared

import app.andrewliang.patches.shared.Constants.COMPATIBILITY_PROCCD
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * The static initializer of ProCCD's signature check class (`zy.a` in 5.5.0). It fills the list of
 * allowed signing-certificate SHA-1 hashes. The first hash is the anchor.
 */
internal object SignatureCheckClassFingerprint : Fingerprint(
    name = "<clinit>",
    returnType = "V",
    filters = listOf(string("eNKBXU2Mb8D89sxLHKEbThXrz/8=")),
)

/**
 * Stops ProCCD from closing itself at start-up when the APK is re-signed or debuggable.
 *
 * `zy.a` reads the signing certificate through `PackageManager`, which reports the certificate that
 * was recorded at install, not the bytes of the patched APK. A standalone (non-root) install is
 * re-signed, so its certificate is not in the allowed list and the app closes: this install needs
 * the patch. A Root Mount (module) install keeps the original Play Store install registered, so the
 * reported certificate is still the original one and the check passes on its own: a module build can
 * turn this patch off.
 */
@Suppress("unused")
val signatureCheckPatch = bytecodePatch(
    name = "Bypass signature check",
    description = "Stops the app from closing at start-up on a re-signed (standalone) install. " +
        "Turn this off for a Root Mount (module) install, which keeps the original signature.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PROCCD)
    // The native checkSig in libArmArchNewEncrypt.so blocks config decryption on a re-signed APK;
    // this pulls in the stub that neutralises it, and ties both to the one user switch.
    dependsOn(nativeSignatureCheckPatch)

    // Two static (Context)V methods call Process.killProcess: one when the signing hash is not in
    // the list, one when the app is debuggable. Both return at once, so start-up goes on.
    execute {
        val checkClass = mutableClassDefBy(SignatureCheckClassFingerprint.method.definingClass)
        val killers = checkClass.methods.filter { method ->
            AccessFlags.STATIC.isSet(method.accessFlags) &&
                method.returnType == "V" &&
                method.parameterTypes.map { it.toString() } == listOf("Landroid/content/Context;") &&
                method.implementation?.instructions?.any { instruction ->
                    val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
                    reference?.definingClass == "Landroid/os/Process;" && reference.name == "killProcess"
                } == true
        }
        if (killers.size != 2) {
            throw PatchException("Expected 2 signature check methods, found ${killers.size}")
        }
        killers.forEach { it.addInstruction(0, "return-void") }
    }
}
