package app.andrewliang.patches.line.shared

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.methodCall
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

/**
 * Builds the set of "+" attach-menu tile types that LINE shows. It walks the entries of the
 * tile-type enum and checks each type itself. The menu, its badges and the chat screen all read
 * this set.
 */
internal object AttachTileTypesFingerprint : Fingerprint(
    returnType = "Ljava/util/LinkedHashSet;",
    parameters = listOf(),
    filters = listOf(
        methodCall(name = "getEntries"),
        methodCall(definingClass = "Ljava/lang/Enum;", name = "ordinal"),
    ),
)

/**
 * Makes the tile-type set drop the tiles whose hide switch is on (GIFT, PAY, CALENDAR). The
 * other return sites of the method only follow a throw, so the last `return-object` is the real
 * one. It is a branch target, so the call replaces it in place and keeps its label.
 */
internal val attachTileTypesPatch = bytecodePatch {
    dependsOn(lineSettingsExtensionPatch)

    execute {
        AttachTileTypesFingerprint.method.apply {
            val index = instructions.indexOfLast { it.opcode == Opcode.RETURN_OBJECT }
            val register = (instructions[index] as OneRegisterInstruction).registerA
            replaceInstruction(
                index,
                "invoke-static/range {v$register .. v$register}, " +
                    "$LINE_SETTINGS->hideAttachTiles(Ljava/util/Set;)V",
            )
            addInstruction(index + 1, "return-object v$register")
        }
    }
}
