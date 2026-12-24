package app.andrewliang.patches.proccd.unlockpremium

import app.andrewliang.patches.proccd.shared.firebaseCollectionPatch
import app.andrewliang.patches.shared.Constants.COMPATIBILITY_PROCCD
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.string
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.util.MethodUtil

private const val BILLING_MANAGER = "Lcom/lightcone/ccdcamera/billing/BillingManager;"

/**
 * The "is premium" gate of ProCCD's BillingManager (`t0()Z` in 5.5.0). It is `return d || b`: it
 * reads exactly two static boolean fields and makes no call. Every premium feature checks it.
 *
 * Name `t0` and the field names drift between versions, and the class name is kept, so the match
 * anchors on shape: BillingManager, returns Z, no parameters, exactly two sget-boolean and no
 * invoke. A sibling (`n0()`) reads one boolean, and the other no-call siblings each have an invoke,
 * so this shape picks out `t0()` alone.
 */
internal object IsPremiumFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf(),
    custom = { method, _ ->
        method.definingClass == BILLING_MANAGER &&
            method.returnType == "Z" &&
            method.parameterTypes.isEmpty() &&
            method.implementation?.instructions?.let { instructions ->
                instructions.count { it.opcode == Opcode.SGET_BOOLEAN } == 2 &&
                    instructions.none { it.opcode.name.startsWith("INVOKE") }
            } == true
    },
)

/**
 * `toString()` of ProCCD's AI background-removal request class (`cq.e0`,
 * `ServerMattingTaskRequest`, in 5.5.0). The anchor string is unique to the class. It leads to the
 * request constructor, whose `vipType` argument carries the VIP flag to the server.
 */
internal object ServerMattingTaskRequestFingerprint : Fingerprint(
    filters = listOf(string("ServerMattingTaskRequest(identity=")),
)

/**
 * The method that builds the AI gateway (`ck.i.f` in 5.5.0). It passes an `isVip` provider (`ck.i$e`,
 * a reference to the premium gate) to the gateway, which sends it with each AI channel check.
 */
internal object AiGatewayProviderFingerprint : Fingerprint(
    filters = listOf(string("entry_gateway_provider_start")),
)

// A new BillingManager method that returns the real subscription state: the premium gate as it was
// before this patch.
private const val REAL_PREMIUM_METHOD = "andrewIsRealPremium"

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock premium",
    description = "Unlocks the premium features. The in-app purchase flow is not needed.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_PROCCD)

    // Each Firebase event carries the premium state, and forced premium is a false state. So
    // Firebase is off for every install that has this patch.
    dependsOn(firebaseCollectionPatch)

    execute {
        val gate = IsPremiumFingerprint.method
        val premiumFields = gate.implementation!!.instructions
            .filter { it.opcode == Opcode.SGET_BOOLEAN }
            .map { (it as ReferenceInstruction).reference as FieldReference }

        // Copy the real check into a new method before the gate is changed: `return d | b`. Each
        // flag is 0 or 1, so `or-int` gives the same result as the gate's `d || b`.
        val realPremium = MutableMethod(
            ImmutableMethod(
                BILLING_MANAGER,
                REAL_PREMIUM_METHOD,
                listOf(),
                "Z",
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value,
                null,
                null,
                MutableMethodImplementation(2),
            ),
        )
        realPremium.addInstructions(
            0,
            """
                sget-boolean v0, ${premiumFields[0]}
                sget-boolean v1, ${premiumFields[1]}
                or-int/2addr v0, v1
                return v0
            """,
        )
        mutableClassDefBy(BILLING_MANAGER).methods.add(realPremium)
        val realPremiumCall = "invoke-static {}, $BILLING_MANAGER->$REAL_PREMIUM_METHOD()Z"

        // The gate is `.locals 1`, so v0 is free at entry.
        gate.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """,
        )

        // The server gives AI quota by the VIP state that the app sends, so the app must send the
        // real state. Forced premium claims VIP for an account that did not pay, and 0 takes the
        // quota from a real subscriber.
        //
        // The AI background-removal request sends `vipType = t0() ? 1 : 0` (the 4th constructor
        // argument, p4). The constructor is `.locals 1`, so p4 is a low register. Set it before its
        // only use (the field store).
        val request = mutableClassDefBy(ServerMattingTaskRequestFingerprint.method.definingClass)
        val constructor = request.methods.first { it.name == "<init>" }
        if (constructor.parameterTypes.getOrNull(3)?.toString() != "I") {
            throw PatchException("ServerMattingTaskRequest constructor shape changed")
        }
        constructor.addInstructions(
            0,
            """
                $realPremiumCall
                move-result p4
            """,
        )

        // The gateway's isVip provider calls the gate. Call the real check in its place, so the
        // channel check and the request send the same state. The move-result after the call stays.
        val gateway = AiGatewayProviderFingerprint.method
        val sites = gateway.implementation!!.instructions
            .filter { it.opcode == Opcode.NEW_INSTANCE }
            .map { ((it as ReferenceInstruction).reference as TypeReference).type }
            .distinct()
            .flatMap { type ->
                classDefBy(type).methods.mapNotNull { method ->
                    val index = method.implementation?.instructions?.indexOfFirst { instruction ->
                        val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
                        reference?.definingClass == BILLING_MANAGER && reference.name == gate.name &&
                            reference.parameterTypes.isEmpty() && reference.returnType == "Z"
                    } ?: -1
                    if (index >= 0) Triple(type, method, index) else null
                }
            }
        if (sites.size != 1) {
            throw PatchException("Expected 1 isVip provider for the AI gateway, found ${sites.size}")
        }
        val (type, method, index) = sites.single()
        mutableClassDefBy(type).methods
            .first { MethodUtil.methodSignaturesMatch(it, method) }
            .replaceInstruction(index, realPremiumCall)
    }
}
