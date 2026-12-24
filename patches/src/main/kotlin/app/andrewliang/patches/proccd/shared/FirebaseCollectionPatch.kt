package app.andrewliang.patches.proccd.shared

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.methodCall
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.AccessFlags
import org.w3c.dom.Element

/**
 * The only app method that logs a Firebase Analytics event (`qy.a.c` in 5.5.0). Every app event
 * wrapper ends here.
 */
internal object LogFirebaseEventFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/util/Map;",
    ),
    filters = listOf(
        methodCall(
            definingClass = "Lcom/google/firebase/analytics/FirebaseAnalytics;",
            parameters = listOf("Ljava/lang/String;", "Landroid/os/Bundle;"),
            returnType = "V",
        ),
    ),
)

// Firebase reads these switches from the manifest. Analytics, Crashlytics and Sessions start on
// their own through FirebaseInitProvider, so the app code has no call to turn them off.
private val firebaseSwitches = mapOf(
    "firebase_analytics_collection_deactivated" to "true",
    "google_analytics_adid_collection_enabled" to "false",
    "firebase_crashlytics_collection_enabled" to "false",
    "firebase_sessions_enabled" to "false",
)

private val firebaseManifestSwitchesPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("No <application> in AndroidManifest.xml")
            val metaData = application.getElementsByTagName("meta-data")
            val existing = (0 until metaData.length)
                .map { metaData.item(it) as Element }
                .associateBy { it.getAttribute("android:name") }
            firebaseSwitches.forEach { (key, value) ->
                // Set a key that is already there, so the manifest never has the key twice.
                val element = existing[key] ?: document.createElement("meta-data").also {
                    it.setAttribute("android:name", key)
                    application.appendChild(it)
                }
                element.setAttribute("android:value", value)
            }
        }
    }
}

/**
 * Stops Firebase Analytics, Crashlytics and Sessions: the app's event logger returns at once, and
 * the manifest turns collection off. "Disable telemetry" and "Unlock premium" both depend on it,
 * so a patched install never reports to Firebase.
 */
internal val firebaseCollectionPatch = bytecodePatch {
    dependsOn(firebaseManifestSwitchesPatch)

    execute {
        LogFirebaseEventFingerprint.method.addInstruction(0, "return-void")
    }
}
