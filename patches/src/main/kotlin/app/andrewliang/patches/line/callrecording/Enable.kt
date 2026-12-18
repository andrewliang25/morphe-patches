package app.andrewliang.patches.line.callrecording

import app.andrewliang.patches.shared.Constants.COMPATIBILITY_LINE
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

/**
 * Exposes LINE's call recording. Both `[Call]` patches depend on this, so the record button and
 * the recording flow are available without a paid plan.
 *
 * It forces two gates true: "the feature is not inactive" and "the account has a plan". The LINE
 * Labs call recording switch must still be on: other code reads the Labs flag directly, and with
 * the switch off LINE makes no recording (`docs/line/calls.md`, "Recording with the LINE Labs
 * switch off"). The server still decides the "REC" capability per call.
 *
 * LINE has two layouts of these gates:
 * - 26.19.x: `premiumcall.a.d()` (feature state is not `INACTIVE`) and `.e()` (`d()` and the
 *   plan).
 * - 26.20.0: the feature state is a sealed type `Inactive` / `Lab(isSupported)` /
 *   `Official(isSupported, …)`. "Not inactive" is `isSupported` of `Lab` and `Official`, and the
 *   plan is a lambda that LINE reads through the recording config.
 */
internal val callRecordingEnablePatch = bytecodePatch {
    compatibleWith(COMPATIBILITY_LINE)

    execute {
        val enabled = CallRecordingEnabledFingerprint.methodOrNull
        val premium = CallRecordingPremiumFingerprint.methodOrNull
        if (enabled != null && premium != null) {
            enabled.addInstructions(0, "const/4 v0, 0x1\nreturn v0")
            premium.addInstructions(0, "const/4 v0, 0x1\nreturn v0")
        } else {
            forceSealedStateGates()
        }
    }
}

/**
 * The 26.20.0 layout. `isSupported` of `Lab` and `Official` returns true, and the plan lambda
 * returns `Boolean.TRUE`. The plan lambda is the one `invoke(Object)` that tests the value for
 * both `Lab` and `Official` and then calls two different `()Z` methods of one other interface
 * (the Lab plan and the Official plan). The Labs lambda calls only one.
 */
private fun BytecodePatchContext.forceSealedStateGates() {
    val lab = CallRecordingLabStateFingerprint.method.definingClass
    val official = CallRecordingOfficialStateFingerprint.method.definingClass

    listOf(lab, official).forEach { type ->
        mutableClassDefBy(type).methods.single {
            it.returnType == "Z" && it.parameterTypes.isEmpty() &&
                !AccessFlags.STATIC.isSet(it.accessFlags)
        }.addInstructions(0, "const/4 p0, 0x1\nreturn p0")
    }

    val stateInterface = classDefBy(lab).interfaces.single()
    val planLambdas = mutableListOf<String>()
    classDefForEach { classDef ->
        val invoke = classDef.methods.firstOrNull { method ->
            method.name == "invoke" && method.returnType == "Ljava/lang/Object;" &&
                method.parameterTypes.map { it.toString() } == listOf("Ljava/lang/Object;")
        } ?: return@classDefForEach
        val instructions = invoke.implementation?.instructions?.toList() ?: return@classDefForEach
        val tested = instructions.filter { it.opcode == Opcode.INSTANCE_OF }
            .map { ((it as ReferenceInstruction).reference as TypeReference).type }
        if (lab !in tested || official !in tested) return@classDefForEach

        val planCalls = instructions.mapNotNull {
            val reference = (it as? ReferenceInstruction)?.reference as? MethodReference
            reference?.takeIf { _ ->
                it.opcode == Opcode.INVOKE_INTERFACE && reference.returnType == "Z" &&
                    reference.parameterTypes.isEmpty() && reference.definingClass != stateInterface
            }
        }
        val owners = planCalls.map { it.definingClass }.toSet()
        if (owners.size == 1 && planCalls.map { it.name }.toSet().size == 2) planLambdas += classDef.type
    }
    val planLambda = planLambdas.singleOrNull()
        ?: throw PatchException("Expected one call recording plan lambda, found $planLambdas")

    mutableClassDefBy(planLambda).methods.first {
        it.name == "invoke" && it.parameterTypes.map { type -> type.toString() } == listOf("Ljava/lang/Object;")
    }.addInstructions(
        0,
        """
            sget-object p0, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;
            return-object p0
        """,
    )
}
