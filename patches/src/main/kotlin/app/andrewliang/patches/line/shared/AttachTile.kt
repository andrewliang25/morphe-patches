package app.andrewliang.patches.line.shared

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.methodCall
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

/**
 * Removes the "+" attach-menu tile [tileClass] in LINE 26.16.0. Each built-in tile extends one
 * obfuscated base class, and the attach-menu filter shows a tile only if the tile's availability
 * predicate returns true. That predicate overrides the one abstract `Z` method of the base class
 * that takes one argument (the other abstract method is `()V`). This makes the override return
 * false while the switch [feature] is on. The switch uses p0: each override writes it before it
 * reads it. LINE 26.17.1 and later do not call the predicate: see [attachTileTypesPatch].
 */
internal fun BytecodePatchContext.hideAttachTile(tileClass: String, feature: String) {
    val tile = mutableClassDefBy(tileClass)
    val predicate = classDefBy(tile.superclass!!).methods.single {
        AccessFlags.ABSTRACT.isSet(it.accessFlags) &&
            it.returnType == "Z" && it.parameterTypes.size == 1
    }
    tile.methods.single {
        it.name == predicate.name &&
            it.parameterTypes.map(CharSequence::toString) ==
            predicate.parameterTypes.map(CharSequence::toString)
    }.returnFalseIfLineSetting(feature, "p0")
}

/**
 * Builds the set of "+" attach-menu tile types that LINE 26.17.1 and later show. It walks the
 * entries of the tile-type enum and checks each type itself. The menu, its badges and the chat
 * screen all read this set. LINE 26.16.0 does not have it.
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
        AttachTileTypesFingerprint.methodOrNull?.apply {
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
