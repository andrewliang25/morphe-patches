package app.andrewliang.patches.line.hideopenchattab

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.fieldAccess

private const val MAIN_TAB = "Ljp/naver/line/android/activity/main/a;"

/**
 * Matches the bottom tab-list builder (`ba8.g.a()` in 26.19.0) by its read of the `SQUARE`
 * (OpenChat) tab constant. The return type keeps the enum's `<clinit>` and switch tables out.
 * Anchors on `SQUARE` only, because the other tab patches change the same method.
 */
internal object OpenChatTabListFingerprint : Fingerprint(
    returnType = "Ljava/util/List;",
    filters = listOf(
        fieldAccess(definingClass = MAIN_TAB, name = "SQUARE"),
    ),
)
