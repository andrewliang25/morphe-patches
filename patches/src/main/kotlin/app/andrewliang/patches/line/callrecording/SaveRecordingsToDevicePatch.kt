package app.andrewliang.patches.line.callrecording

import app.andrewliang.patches.line.shared.lineSettingsExtensionPatch
import app.andrewliang.patches.line.shared.markLineSettingIncluded
import app.andrewliang.patches.line.shared.readLineSetting
import app.andrewliang.patches.shared.Constants.COMPATIBILITY_LINE
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

/**
 * Saves each finished call recording to the phone's Movies/LINE folder instead of sharing it to
 * Keep Memo. Keep Memo refuses files over 1 GB. Use the "Save recordings to device" switch to
 * turn it off.
 *
 * After a call, LINE sends an automatic export request to its export router (`zn7/a.a()` in
 * 26.19.2, `fo7/e.a()` in 26.20.0). For that request the router reads its default destination from a field that the
 * constructor sets to `KEEP_MEMO`. While the switch is on, the patch gives `DEVICE_STORAGE`
 * instead. That is the path of LINE's own "Save to device" menu item. The register is the
 * `instance-of` result that selected the automatic request, so it is dead at this point.
 */
@Suppress("unused")
val saveRecordingsToDevicePatch = bytecodePatch(
    name = "[Call] Save recordings to device",
    description = "Saves each call recording to the Movies/LINE folder on your phone instead of " +
        "sharing it to Keep Memo, which refuses files over 1 GB.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LINE)

    dependsOn(lineSettingsExtensionPatch)

    execute {
        val (method, index, destinationType) = exportRouterDefaultRead()
        val register = (method.implementation!!.instructions.elementAt(index) as TwoRegisterInstruction).registerA

        method.addInstructionsWithLabels(
            index,
            readLineSetting("saveCallRecordingsToDevice", "v$register") +
                """
                    if-eqz v$register, :keep
                    sget-object v$register, $destinationType->DEVICE_STORAGE:$destinationType
                    goto :done
                """,
            ExternalLabel("keep", method.getInstruction(index)),
            ExternalLabel("done", method.getInstruction(index + 1)),
        )

        markLineSettingIncluded("saveCallRecordingsToDevice")
    }
}

/**
 * The read of the export router's default destination on the branch of the automatic request:
 * the method, the index of the `iget-object`, and the destination enum type.
 *
 * The router is the class whose constructor stores `KEEP_MEMO` of the destination enum (the enum
 * that also has `DEVICE_STORAGE`) in a field of its own. A data class of the recording pipeline
 * does the same, so the router is also the one class that reads that field right after an
 * `instance-of` + `if-eqz` and before a `goto`. R8 renames every class here and in 26.20.0 moved
 * the upload classes into another package, so the match uses only this shape.
 */
private fun BytecodePatchContext.exportRouterDefaultRead(): Triple<MutableMethod, Int, String> {
    data class Site(val type: String, val name: String, val parameters: List<String>, val index: Int)
    val sites = mutableListOf<Site>()
    classDefForEach { classDef ->
        val constructor = classDef.methods.firstOrNull { it.name == "<init>" } ?: return@classDefForEach
        val code = constructor.implementation?.instructions?.toList() ?: return@classDefForEach
        val destinationType = code.firstNotNullOfOrNull {
            ((it as? ReferenceInstruction)?.reference as? FieldReference)
                ?.takeIf { field -> it.opcode == Opcode.SGET_OBJECT && field.name == "KEEP_MEMO" }
                ?.type
        } ?: return@classDefForEach
        val stored = code.any {
            it.opcode == Opcode.IPUT_OBJECT &&
                ((it as ReferenceInstruction).reference as FieldReference).let { field ->
                    field.definingClass == classDef.type && field.type == destinationType
                }
        }
        if (!stored) return@classDefForEach
        if (classDefByOrNull(destinationType)?.fields?.any { it.name == "DEVICE_STORAGE" } != true) {
            return@classDefForEach
        }

        classDef.methods.forEach { method ->
            val instructions = method.implementation?.instructions?.toList() ?: return@forEach
            instructions.indices.forEach { index ->
                val read = instructions[index]
                val isDefaultRead = index >= 2 && read.opcode == Opcode.IGET_OBJECT &&
                    ((read as ReferenceInstruction).reference as FieldReference).let { field ->
                        field.definingClass == classDef.type && field.type == destinationType
                    } &&
                    instructions[index - 2].opcode == Opcode.INSTANCE_OF &&
                    instructions[index - 1].opcode == Opcode.IF_EQZ &&
                    instructions.getOrNull(index + 1)?.opcode.let { it == Opcode.GOTO || it == Opcode.GOTO_16 } &&
                    (read as TwoRegisterInstruction).registerA ==
                    (instructions[index - 2] as TwoRegisterInstruction).registerA
                if (isDefaultRead) {
                    sites += Site(classDef.type, method.name, method.parameterTypes.map { it.toString() }, index)
                }
            }
        }
    }
    val site = sites.singleOrNull()
        ?: throw PatchException("Expected one call recording export router default read, found $sites")
    val method = mutableClassDefBy(site.type).methods.first {
        it.name == site.name && it.parameterTypes.map { type -> type.toString() } == site.parameters
    }
    val destinationType = ((method.implementation!!.instructions.elementAt(site.index) as ReferenceInstruction)
        .reference as FieldReference).type
    return Triple(method, site.index, destinationType)
}
