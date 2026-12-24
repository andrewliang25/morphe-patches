package app.andrewliang.patches.proccd.disabletelemetry

import app.andrewliang.patches.proccd.shared.firebaseCollectionPatch
import app.andrewliang.patches.shared.Constants.COMPATIBILITY_PROCCD
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.AccessFlags

/**
 * The one-time device info upload to Lightcone's `instrace/deviceInfo/v3/add` (`ey.b.a` in 5.5.0).
 */
internal object SendDeviceInfoFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    filters = listOf(
        string("DeviceInfo"),
        string("SP_SEND_DEVICE_INFO"),
    ),
)

private const val SEARCH_RESULT_REQUEST =
    "Lcom/lightcone/api/services/backendservicedescription/apptraceserver/ProccdSearchResultRequest;"
private const val SEARCH_RESULT_RESPONSE =
    "Lcom/lightcone/api/services/backendservicedescription/apptraceserver/ProccdSearchResultResponse;"

/**
 * The suspend method that posts the search text to Lightcone's `instrace/proccd/searchResult`
 * (`ri.c.a` in 5.5.0). The interface method has the same shape but no body.
 */
internal object SendSearchResultFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    custom = { method, _ ->
        method.implementation != null &&
            method.parameterTypes.size == 2 &&
            method.parameterTypes.first().toString() == SEARCH_RESULT_REQUEST
    },
)

/**
 * The monthly usage beacon of the bundled Tencent PAG library (`y70.e.b` in 5.5.0).
 */
internal object PagBeaconFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;"),
    filters = listOf(string("https://otheve.beacon.qq.com/analytics/v2_upload")),
)

@Suppress("unused")
val disableTelemetryPatch = bytecodePatch(
    name = "Disable telemetry",
    description = "Stops usage events, crash reports, the device info upload and the search text " +
        "report. Downloads, purchases and AI features keep working.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PROCCD)

    dependsOn(firebaseCollectionPatch)

    // Each sender returns at entry. The registers written are free there.
    execute {
        SendDeviceInfoFingerprint.method.addInstruction(0, "return-void")

        // The caller only logs the result, so return a success response (code 100) at once.
        SendSearchResultFingerprint.method.addInstructions(
            0,
            """
                new-instance v0, $SEARCH_RESULT_RESPONSE
                const/16 v1, 0x64
                const-string v2, ""
                invoke-direct {v0, v1, v2}, $SEARCH_RESULT_RESPONSE-><init>(ILjava/lang/String;)V
                return-object v0
            """,
        )

        PagBeaconFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """,
        )
    }
}
