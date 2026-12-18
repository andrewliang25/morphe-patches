package app.andrewliang.patches.line.keepunsent

import app.andrewliang.patches.line.shared.lineSettingsExtensionPatch
import app.andrewliang.patches.line.shared.markLineSettingIncluded
import app.andrewliang.patches.line.shared.readLineSetting
import app.andrewliang.patches.shared.Constants.COMPATIBILITY_LINE
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OffsetInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

private const val SQLITE_DATABASE = "Landroid/database/sqlite/SQLiteDatabase;"
private const val EXTENSION = "Lapp/andrewliang/extension/KeepUnsentMessages;"
private const val MARK_UNSENT = "markUnsent(${SQLITE_DATABASE}J)V"

/** Highest register addressable by the 4-bit operands of `invoke-*` (35c) and `iget-*` (22c). */
private const val MAX_NIBBLE_REGISTER = 15

@Suppress("unused")
val keepUnsentMessagesPatch = bytecodePatch(
    name = "[Chat] Keep unsent messages",
    description = "Keeps messages that others unsend in 1:1 and group chats, with a red " +
        "\"Unsent\" label next to the time. OpenChat is not covered.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LINE)

    dependsOn(lineSettingsExtensionPatch)

    // An incoming unsend is applied by the la8.x lambda, which rewrites chat_history.type to
    // na8.c.UNSENT and NULLs content/parameter/attachement_type/locations, then drops the row from
    // the search index and deletes its reactions + multiple_image_message_mapping rows. All of
    // that hangs off one guard:
    //
    //     invoke-virtual {v6}, Lna8/c;->g()Z   # already an unsend tombstone?
    //     move-result v6
    //     if-eqz v6, :cond_1                   # no  -> run the destructive block
    //     goto/16 :goto_c                      # yes -> skip it all, return the row unchanged
    //
    // Forcing the guard register non-zero always takes the "skip" branch, so the message survives
    // intact — text, media, reactions, search-index entry. LINE never learns it was recalled, so the
    // extension marks the row, and addUnsentLabel shows a red "Unsent" label in the place of LINE's
    // "Edited" label.
    //
    // The guard is located by instruction shape, not by name — na8.c and its g() drift — and the
    // SQLiteDatabase field read (la8.b3.b) likewise comes from the method's own bytecode.
    execute {
        val method = UnsendMessageDbWriteFingerprint.method
        val instructions = method.implementation!!.instructions.toList()

        // The guard: a no-arg boolean call whose result is immediately branched on to the
        // "already unsent, skip everything" exit. R8 writes that branch in one of two forms:
        // `if-eqz` over an unconditional jump to the exit (26.19.x), or one `if-nez` to the exit
        // (26.20.0). No other call in this method has either shape. skipBranch is the index of the
        // instruction that jumps to the exit.
        val gotos = setOf(Opcode.GOTO, Opcode.GOTO_16, Opcode.GOTO_32)
        var skipBranch = -1
        val guardIndex = instructions.indices.firstOrNull { index ->
            val reference = (instructions[index] as? ReferenceInstruction)?.reference as? MethodReference
            val isGuardCall = instructions[index].opcode == Opcode.INVOKE_VIRTUAL &&
                reference?.returnType == "Z" &&
                reference.parameterTypes.isEmpty() &&
                instructions.getOrNull(index + 1)?.opcode == Opcode.MOVE_RESULT
            if (!isGuardCall) return@firstOrNull false
            val branch = instructions.getOrNull(index + 2)?.opcode
            skipBranch = when {
                branch == Opcode.IF_EQZ && instructions.getOrNull(index + 3)?.opcode in gotos -> index + 3
                branch == Opcode.IF_NEZ -> index + 2
                else -> -1
            }
            skipBranch >= 0
        } ?: throw PatchException("unsend: already-unsent guard not found in ${method.definingClass}")

        val guardRegister = (instructions[guardIndex + 1] as OneRegisterInstruction).registerA

        // The fetched row (na8.b), taken from whatever the guard reads its receiver off. The block
        // reads the message id off this row, and the skip target returns it.
        val guardReceiverRegister = (instructions[guardIndex] as FiveRegisterInstruction).registerC
        val rowReadIndex = (guardIndex - 1 downTo 0).firstOrNull { index ->
            instructions[index].opcode == Opcode.IGET_OBJECT &&
                (instructions[index] as TwoRegisterInstruction).registerA == guardReceiverRegister
        } ?: throw PatchException("unsend: guard receiver read not found in ${method.definingClass}")
        val rowRegister = (instructions[rowReadIndex] as TwoRegisterInstruction).registerB

        // The block reads the message id itself: the same field as the first `iget-wide` on the
        // row class in the method. Which of the row's longs it is (local or server id) does not
        // matter, because the extension's WHERE clause accepts either. The block then jumps
        // straight to the skip target, which must return the row. Every other register is dead
        // there, so any free low pair can take the id. Do not fall into the original guard branch:
        // the long pair then meets the stock path, which still reads those registers as objects,
        // and ART rejects the method.
        val rowType = ((instructions[rowReadIndex] as ReferenceInstruction).reference as FieldReference)
            .definingClass
        val idField = instructions.firstNotNullOfOrNull {
            val reference = (it as? ReferenceInstruction)?.reference as? FieldReference
            reference.takeIf { _ ->
                it.opcode == Opcode.IGET_WIDE && reference?.definingClass == rowType
            }
        } ?: throw PatchException("unsend: message id field of $rowType not found in ${method.definingClass}")

        val skipTarget = branchTarget(instructions, skipBranch)
        val skipReturn = instructions.getOrNull(skipTarget)
        if (skipReturn?.opcode != Opcode.RETURN_OBJECT ||
            (skipReturn as OneRegisterInstruction).registerA != rowRegister
        ) {
            throw PatchException("unsend: skip target does not return the row in ${method.definingClass}")
        }

        // Registers whose type is proven before the guard. The lambda's parameter is `check-cast`ed
        // at the method head, and that cast dominates our injection point, so such a register still
        // holds that type where we inject — which a field read taken from inside the skipped block
        // does not by itself establish.
        val castRegisters = (0 until guardIndex).mapNotNull { index ->
            val instruction = instructions[index]
            if (instruction.opcode != Opcode.CHECK_CAST) return@mapNotNull null
            val type = ((instruction as ReferenceInstruction).reference as? TypeReference)?.type
                ?: return@mapNotNull null
            (instruction as OneRegisterInstruction).registerA to type
        }.toMap()

        // The transaction's SQLiteDatabase, read off the la8.b3 receiver. Reuse that exact field
        // reference and holder register rather than hardcoding la8.b3.b. The field reference
        // travels safely (it is position-independent). The register number only does if the
        // register provably holds the field's owner at the injection point, so require a
        // dominating cast. That also rejects the other SQLiteDatabase read in this method
        // (ma8.t0.a), whose holder register is reassigned without a cast.
        //
        // Search the whole method, not just from the guard onwards: on 26.11.0 this read sat
        // inside the block the guard skips, but on 26.14.0 R8 hoisted every la8.b3 field read
        // into the prologue, ahead of the guard. Both versions select the same instruction,
        // because it is the first SQLiteDatabase read in the method either way.
        val databaseRead = instructions.indices.firstNotNullOfOrNull { index ->
            val reference = (instructions[index] as? ReferenceInstruction)?.reference as? FieldReference
            if (instructions[index].opcode != Opcode.IGET_OBJECT || reference?.type != SQLITE_DATABASE) {
                return@firstNotNullOfOrNull null
            }
            val holderRegister = (instructions[index] as TwoRegisterInstruction).registerB
            if (castRegisters[holderRegister] != reference.definingClass) {
                return@firstNotNullOfOrNull null
            }
            reference to holderRegister
        }
        val (databaseField, databaseHolderRegister) = databaseRead
            ?: throw PatchException("unsend: SQLiteDatabase field read not found in ${method.definingClass}")

        // v0-v15 only for iget-object (22c) and invoke-static (35c). Referencing v16+ there is
        // silently mis-assembled. On 26.11.0 these are v1/v6/v7, but the method is `.locals 29`,
        // so a future version could spill them. Fail loudly rather than keeping messages with no
        // label: an unmarked kept message is indistinguishable from one that was never unsent.
        val messageIdRegister = (0 until MAX_NIBBLE_REGISTER).first { register ->
            register !in setOf(guardRegister, databaseHolderRegister, rowRegister) &&
                register + 1 !in setOf(guardRegister, databaseHolderRegister, rowRegister)
        }
        val highestRegister = maxOf(
            guardRegister,
            databaseHolderRegister,
            rowRegister,
            messageIdRegister + 1,
        )
        if (highestRegister > MAX_NIBBLE_REGISTER) {
            throw PatchException(
                "unsend: guard/database/message-id registers spilled past " +
                    "v$MAX_NIBBLE_REGISTER (highest is v$highestRegister) " +
                    "in ${method.definingClass}",
            )
        }

        // The guard register is dead here (the skipped block reassigns it immediately), so it is
        // free to borrow for the database reference.
        //
        // A row that is already a tombstone (non-zero) skips the block as before. With the setting
        // off, the guard is 0, so the stock unsend runs. A marked row jumps to the skip target.
        method.addInstructionsWithLabels(
            guardIndex + 2,
            """
                if-nez v$guardRegister, :stock
            """ + readLineSetting("keepUnsentMessages", "v$guardRegister") + """
                if-eqz v$guardRegister, :stock
                iget-object v$guardRegister, v$databaseHolderRegister, ${databaseField.definingClass}->${databaseField.name}:${databaseField.type}
                iget-wide v$messageIdRegister, v$rowRegister, ${idField.definingClass}->${idField.name}:${idField.type}
                invoke-static {v$guardRegister, v$messageIdRegister, v${messageIdRegister + 1}}, $EXTENSION->$MARK_UNSENT
                goto/16 :skip
            """,
            ExternalLabel("stock", method.getInstruction(guardIndex + 2)),
            ExternalLabel("skip", method.getInstruction(skipTarget)),
        )
        markLineSettingIncluded("keepUnsentMessages")

        addUnsentLabel()
    }
}

/** The index of the instruction that the branch at [index] jumps to. */
private fun branchTarget(instructions: List<Instruction>, index: Int): Int {
    var address = 0
    val addresses = instructions.map { instruction -> address.also { address += instruction.codeUnits } }
    val target = addresses[index] + (instructions[index] as OffsetInstruction).codeOffset
    return addresses.indexOf(target)
}
