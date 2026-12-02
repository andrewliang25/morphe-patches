package app.andrewliang.patches.line.hideopenchattab

import app.andrewliang.patches.line.shared.lineSettingsExtensionPatch
import app.andrewliang.patches.line.shared.markLineSettingIncluded
import app.andrewliang.patches.line.shared.skipTab
import app.andrewliang.patches.shared.Constants.COMPATIBILITY_LINE
import app.morphe.patcher.patch.bytecodePatch

@Suppress("unused")
val hideOpenChatTabPatch = bytecodePatch(
    name = "[Tab] Hide OpenChat tab",
    description = "Removes the OpenChat tab from the bottom bar.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_LINE)

    dependsOn(lineSettingsExtensionPatch)

    // Skip the SQUARE `sget-object` + `ArrayList.add` pair while the setting is on. The branch keeps
    // its trailing `goto`, so the slot stays empty and no later tab in the chain moves in.
    execute {
        OpenChatTabListFingerprint.method.skipTab(
            OpenChatTabListFingerprint.instructionMatches[0].index,
            "hideOpenChatTab",
        )
        markLineSettingIncluded("hideOpenChatTab")
    }
}
