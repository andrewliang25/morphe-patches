package app.andrewliang.patches.line.groupnotifications

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.Opcode

/**
 * The shared notification sender (`h34.f.b(String, int, int, builder, boolean)` in 26.19.2). The
 * arguments are the tag, the id, the id of the group summary (-1 for none), LINE's notification
 * builder and a flag for wearables.
 *
 * Both message paths end here: FCM push and the LEGY connection. The class names drift, so the
 * match uses the wearable tag `EXCLUDED_NOTIFICATION` and the androidx
 * `NotificationManagerCompat.notify(String, int, Notification)` call. R8 renames that call, so it is
 * matched by its signature. [instructionMatches] are, in order: the string, then the call that posts
 * the notification. A second call after it posts the group summary.
 */
internal object NotificationSenderFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "I", "I", "L", "Z"),
    filters = listOf(
        string("EXCLUDED_NOTIFICATION"),
        methodCall(
            returnType = "V",
            parameters = listOf("Ljava/lang/String;", "I", "Landroid/app/Notification;"),
        ),
    ),
)

/**
 * The sibling of [NotificationSenderFingerprint] that removes a notification
 * (`h34.f.a(tag, id, summaryId, group)` in 26.19.2). [instructionMatches] has one entry: the
 * `NotificationManager.cancel(String, int)` call. The `cancel(int)` call of the group summary does
 * not match.
 */
internal object NotificationCancelFingerprint : Fingerprint(
    classFingerprint = NotificationSenderFingerprint,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "I", "I", "Ljava/lang/String;"),
    filters = listOf(
        methodCall(
            definingClass = "Landroid/app/NotificationManager;",
            name = "cancel",
            parameters = listOf("Ljava/lang/String;", "I"),
        ),
    ),
)

/**
 * The coroutine that loads the large icon of a message notification (`k34.n`, the class of
 * `MessageNotificationRegistrant$getIconBitmap$2`, in 26.19.2). For the start of a group call, it gets
 * the picture of the chat with a static helper: `yi8.t.a(helper, chatId, null)` in 26.19.2. The
 * helper is made with `new helper(Context)`. The string is the only one in this method, and is also
 * in one other method, of another shape. [instructionMatches] are the string, then the call to the
 * helper.
 */
internal object ChatPictureFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        string("LINEAND-201318"),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            returnType = "Landroid/graphics/Bitmap;",
            parameters = listOf("L", "Ljava/lang/String;", "Ljava/lang/String;"),
        ),
    ),
)
