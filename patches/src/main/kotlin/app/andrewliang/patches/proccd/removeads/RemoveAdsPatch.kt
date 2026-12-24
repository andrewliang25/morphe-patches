package app.andrewliang.patches.proccd.removeads

import app.andrewliang.patches.shared.Constants.COMPATIBILITY_PROCCD
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.methodCall
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.string
import org.w3c.dom.Element

/**
 * The global ad gate of ProCCD's AdManager (`gi.n.n()Z` in 5.5.0). The interstitial manager logs
 * the same "gate failed" text, but with the tag "AdmobManager", so the "AdManager" tag tells them
 * apart.
 */
internal object AdRequestGateFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        methodCall(name = "canRequestAds", returnType = "Z"),
        string("AdManager"),
        string("Ad request gate failed"),
    ),
)

// Each provider starts its SDK at process start, before the ad gate runs: the AppLovin SDK (only an
// AdMob mediation adapter) and the Google Mobile Ads SDK.
private val adInitProviders = listOf(
    "com.applovin.sdk.AppLovinInitProvider",
    "com.google.android.gms.ads.MobileAdsInitProvider",
)

private val removeAdInitProvidersPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { document ->
            val providers = document.getElementsByTagName("provider")
            val byName = (0 until providers.length)
                .map { providers.item(it) as Element }
                .associateBy { it.getAttribute("android:name") }
            adInitProviders.forEach { name ->
                val provider = byName[name] ?: throw PatchException("No $name in AndroidManifest.xml")
                provider.parentNode.removeChild(provider)
            }
        }
    }
}

@Suppress("unused")
val removeAdsPatch = bytecodePatch(
    name = "Remove ads",
    description = "Removes the banner and full-screen ads. The ad SDKs do not start.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PROCCD)

    dependsOn(removeAdInitProvidersPatch)

    // Every ad path checks this gate: while it is false, the Mobile Ads SDK is not initialized
    // and no banner or interstitial loads. v0 is free at entry.
    execute {
        AdRequestGateFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """,
        )
    }
}
