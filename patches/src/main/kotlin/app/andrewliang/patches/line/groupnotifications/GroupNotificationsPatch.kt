package app.andrewliang.patches.line.groupnotifications

import app.andrewliang.patches.line.shared.lineSettingsExtensionPatch
import app.andrewliang.patches.line.shared.markLineSettingIncluded
import app.andrewliang.patches.shared.Constants.COMPATIBILITY_LINE
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val ENHANCER = "Lapp/andrewliang/extension/LineNotificationEnhancer;"

/**
 * Shows the last messages of a chat in its notification. Use the "Show recent messages by chat in
 * notifications" switch to turn it off.
 *
 * The extension posts the notification in place of LINE's call, so that it can post LINE's own
 * notification if the changed one fails. It changes only notifications with LINE's message tag.
 */
@Suppress("unused")
val groupNotificationsPatch = bytecodePatch(
    name = "[Notification] Show recent messages by chat in notifications",
    description = "The notification of a chat shows its last 8 messages, and in a group the sender " +
        "of each one, under the picture of the group. LINE shows only the newest message. " +
        "A sticker shows as a picture. " +
        "The buttons of the notification stay. " +
        "Calls and other notifications do not change.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LINE)

    dependsOn(lineSettingsExtensionPatch)

    execute {
        val sender = NotificationSenderFingerprint.method
        val notifyMatch = NotificationSenderFingerprint.instructionMatches[1]
        // C is the NotificationManagerCompat. D, E and F are the tag, the id and the notification.
        val notify = notifyMatch.instruction as FiveRegisterInstruction
        // The extension returns null when it posted the notification itself. Otherwise LINE's own
        // call posts what it returns, so a failure in the extension still shows LINE's notification.
        // F is not read again after the call, so the patch can write the result into it.
        sender.addInstructionsWithLabels(
            notifyMatch.index,
            """
                invoke-static {v${notify.registerD}, v${notify.registerE}, v${notify.registerF}}, $ENHANCER->notify(Ljava/lang/String;ILandroid/app/Notification;)Landroid/app/Notification;
                move-result-object v${notify.registerF}
                if-eqz v${notify.registerF}, :posted
            """,
            ExternalLabel("posted", sender.getInstruction(notifyMatch.index + 1)),
        )

        // The sibling that removes a notification: the tag, the id, the summary id and the group.
        val cancel = mutableClassDefBy(sender.definingClass).methods.single { method ->
            method.returnType == "V" &&
                method.parameterTypes.map { it.toString() } ==
                listOf("Ljava/lang/String;", "I", "I", "Ljava/lang/String;")
        }
        val cancelIndex = cancel.implementation!!.instructions.indexOfFirst { instruction ->
            instruction.opcode == Opcode.INVOKE_VIRTUAL &&
                ((instruction as ReferenceInstruction).reference as MethodReference).let {
                    it.definingClass == "Landroid/app/NotificationManager;" && it.name == "cancel" &&
                        it.parameterTypes.size == 2
                }
        }
        check(cancelIndex >= 0) { "could not find the cancel call next to the notification sender" }
        val cancelCall = cancel.implementation!!.instructions.elementAt(cancelIndex) as FiveRegisterInstruction
        cancel.addInstructions(
            cancelIndex + 1,
            "invoke-static {v${cancelCall.registerD}, v${cancelCall.registerE}}, " +
                "$ENHANCER->onCancel(Ljava/lang/String;I)V",
        )

        // The picture of a group: LINE's own helper, which the extension calls in the background.
        val helper = ChatPictureFingerprint.method.implementation!!.instructions.mapNotNull { instruction ->
            if (instruction.opcode != Opcode.INVOKE_STATIC) return@mapNotNull null
            val reference = (instruction as ReferenceInstruction).reference as MethodReference
            reference.takeIf {
                it.returnType == "Landroid/graphics/Bitmap;" &&
                    it.parameterTypes.map { type -> type.toString() } ==
                    listOf(it.definingClass, "Ljava/lang/String;", "Ljava/lang/String;")
            }
        }.distinct().single()
        val helperClass = helper.definingClass
        check(
            classDefBy(helperClass).methods.any { method ->
                method.name == "<init>" && method.parameterTypes.map { it.toString() } == listOf("Landroid/content/Context;")
            },
        ) { "the chat picture helper has no constructor for a Context" }
        // p0 to p3 are the Context, the chat id, and two nulls (a register for the helper, and its
        // last argument). The stub can have no other register.
        val stub = mutableClassDefBy(ENHANCER).methods.single { it.name == "chatPicture" }
        check(stub.parameterTypes.size == 4) { "chatPicture must keep its four parameters" }
        stub.addInstructions(
            0,
            """
                new-instance p2, $helperClass
                invoke-direct {p2, p0}, $helperClass-><init>(Landroid/content/Context;)V
                invoke-static {p2, p1, p3}, $helper
                move-result-object p0
                return-object p0
            """,
        )

        markLineSettingIncluded("groupNotifications")
    }
}
