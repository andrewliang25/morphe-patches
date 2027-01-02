package app.andrewliang.patches.line.fixlocationmaps

import app.andrewliang.patches.line.gmscoreauth.morpheMicrogCertSwitchPatch
import app.andrewliang.patches.line.gmscoreauth.morpheMicrogVisibilityPatch
import app.andrewliang.patches.shared.Constants.COMPATIBILITY_LINE
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.smali.ExternalLabel

private const val EXTENSION_CLASS = "Lapp/andrewliang/extension/LocationMaps;"

@Suppress("unused")
val fixLocationMapsPatch = bytecodePatch(
    name = "[Fix] Restore location maps via Morphe MicroG",
    description = "Shows maps again on a re-signed build, with OpenFreeMap tiles. It needs " +
        "Morphe MicroG 7.0.0 or later. Root Mount does not need it.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LINE)

    dependsOn(morpheMicrogVisibilityPatch, morpheMicrogCertSwitchPatch)

    extendWith("extensions/extension.mpe")

    // Google decides whether a map may draw from the API key plus the app's signing certificate.
    // The renderer reports both from a Play Services process, not from LINE, so no patch can
    // correct the certificate — see the extension for the full path. What a patch CAN do is hand
    // LINE a different renderer.
    //
    // `fo/p.b` is where LINE resolves the context it loads the renderer from, and all three of its
    // callers are in `fo/p`, so this one injection covers every map surface in the app.
    //
    // Only this method moves. `DynamiteModule` holds its own "com.google.android.gms" literal, and
    // rewriting that would send ads, vision, ML Kit and TFLite to Morphe MicroG as well — the same trap
    // "[Fix] Restore chat backup sign-in via Morphe MicroG" avoids by overriding one client
    // instead of the shared base class.
    execute {
        val method = MapsModuleContextFingerprint.method

        // The extension returns null when Morphe MicroG is missing, or too old to carry a renderer,
        // and the branch then falls into the original body, which keeps talking to Play Services.
        // So the patch changes nothing on a device that cannot serve the map.
        //
        // v0 is safe to use: the method declares it, and its own first instruction overwrites it
        // (`sget-object v0, Lfo/p;->a`), so nothing downstream reads what this leaves behind.
        // The label binds to a real instruction. A label written inside an injected block is
        // resolved against the block's own addresses and would branch into the middle of an
        // earlier instruction.
        method.addInstructionsWithLabels(
            0,
            """
                invoke-static { p0 }, $EXTENSION_CLASS->getMapsContext(Landroid/content/Context;)Landroid/content/Context;
                move-result-object v0
                if-eqz v0, :original
                return-object v0
            """,
            ExternalLabel("original", method.getInstruction(0)),
        )
    }
}
