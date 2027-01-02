package app.andrewliang.patches.line.gmscoreauth

import app.andrewliang.patches.line.shared.lineSettingsExtensionPatch
import app.andrewliang.patches.line.shared.markLineSettingIncluded
import app.andrewliang.patches.shared.Constants.COMPATIBILITY_LINE
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import org.w3c.dom.Element
import org.w3c.dom.Node

/** Play Services' own package, returned by the shared GMS client base class. */
internal const val GMS_PACKAGE = "com.google.android.gms"

/** Morphe MicroG's packages: 8.0.0 and later, then 7.x. `MorpheMicrog` picks one at run time. */
private val MICROG_PACKAGES = listOf("app.morphe.android.gms", "app.revanced.android.gms")

private const val MORPHE_MICROG_CLASS = "Lapp/andrewliang/extension/MorpheMicrog;"

internal const val GOOGLE_ACCOUNT_TYPE = "com.google"

internal const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"

internal const val GMS_CHOOSE_ACCOUNT_ACTION = "com.google.android.gms.common.account.CHOOSE_ACCOUNT"

/** Also the class name GmsCore uses: its namespace stays `com.google.android.gms`. */
internal const val GMS_GET_TOKEN_CLASS = "com.google.android.gms.auth.GetToken"

internal const val GMS_AUTH_SERVICE_ACTION = "com.google.android.gms.auth.service.START"

/**
 * Meta-data GmsCore reads to override the certificate it reports for a package. Generic — no
 * allow-list — so GmsCore needs no fork. Morphe MicroG 8.x still reads this 7.x key.
 *
 * Only reached while LINE keeps its own package name: GmsCore spoofs the caller's *name* first and
 * looks the certificate up under the spoofed name, so renaming the package (as the YouTube/Photos
 * GmsCore patches do) silently defeats this. Device-confirmed both ways.
 */
private const val META_SPOOFED_SIGNATURE = "app.revanced.android.gms.SPOOFED_PACKAGE_SIGNATURE"

/**
 * LINE's original (lineage-root, SDK 24–32) signer, **lowercase** — GmsCore's own digest comes from
 * `String.format("%02x")` and goes to Google verbatim as `client_sig`, so the override must match
 * that shape. (`fixpushnotifications` needs the same certificate UPPERCASE, because LINE's `rl.h.b`
 * uppercases for `X-Android-Cert`.)
 *
 * Fallback if Google refuses: the rotated SDK 33+ signer `6a2927d945aea6571e1da5566802f25045d367bd`.
 * Re-derive both with `apksigner verify --print-certs base.apk` on a version bump.
 */
private const val LINE_ORIGINAL_CERT_SHA1 = "89396dc419292473972813922867e6973d6f5c50"

/**
 * Shows the "Check Morphe MicroG certificate" switch. The three Morphe MicroG patches share the switch, so
 * they depend on this nameless patch, which marks it only once.
 */
internal val morpheMicrogCertSwitchPatch = bytecodePatch {
    dependsOn(lineSettingsExtensionPatch)

    execute {
        markLineSettingIncluded("checkMicrogCert")
    }
}

private fun Node.hasChild(tag: String, name: String) =
    (0 until childNodes.length)
        .map { childNodes.item(it) }
        .any { it is Element && it.tagName == tag && it.getAttribute("android:name") == name }

/**
 * Package visibility for Morphe MicroG, shared by the three Morphe MicroG patches. LINE is `targetSdk 30+`,
 * so without these entries every lookup fails as "package not found". Morphe MicroG needs no entry for
 * LINE: 7.x targets SDK 29, and 8.x holds `QUERY_ALL_PACKAGES`.
 */
internal val morpheMicrogVisibilityPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { document ->
            val manifest = document.getElementsByTagName("manifest").item(0)

            val queries = (0 until manifest.childNodes.length)
                .map { manifest.childNodes.item(it) }
                .firstOrNull { it is Element && it.tagName == "queries" }
                ?: manifest.appendChild(document.createElement("queries"))

            MICROG_PACKAGES.filterNot { queries.hasChild("package", it) }.forEach { name ->
                queries.appendChild(
                    document.createElement("package").apply {
                        setAttribute("android:name", name)
                    },
                )
            }
        }
    }
}

/**
 * Manifest half: package visibility for GmsCore, and the certificate override it reads back.
 * Nameless, so it stays an internal dependency rather than a separate entry in the Manager list.
 */
internal val gmsCoreAuthManifestPatch = resourcePatch {
    dependsOn(morpheMicrogVisibilityPatch)

    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0)

            // Applying twice must not leave two entries — PackageSpoofUtils reads whichever the
            // platform returns first, making the effective value ambiguous.
            if (!application.hasChild("meta-data", META_SPOOFED_SIGNATURE)) {
                application.appendChild(
                    document.createElement("meta-data").apply {
                        setAttribute("android:name", META_SPOOFED_SIGNATURE)
                        setAttribute("android:value", LINE_ORIGINAL_CERT_SHA1)
                    },
                )
            }
        }
    }
}

/**
 * Restores Google sign-in for chat-history backup on re-signed builds by routing the Drive account
 * picker and token fetch to GmsCore, leaving the rest of Play Services alone.
 *
 * An Android OAuth client is keyed to (package name, signing certificate), so re-signing means no
 * client matches and Google refuses the `drive.appdata` grant with `UNREGISTERED_ON_API_CONSOLE`.
 * LINE never reports the certificate itself, so — unlike `fixpushnotifications` — there is no value
 * in the APK to correct. GmsCore builds the token request in userspace and *can* be told to report
 * LINE's original certificate (the manifest meta-data above), which is device-proven to turn the
 * refusal into a `drive.appdata` consent flow under `jp.naver.line.android`.
 *
 * The backup flow needs two things from Play Services — an account *name*
 * (`AccountPicker.newChooseAccountIntent` → extra `authAccount`) and a token for it
 * (`GoogleAuthUtil.getToken`) — reached through the five sites below. Everything else (Maps, ML Kit,
 * FCM, anything Pay touches) keeps talking to real Play Services, so the "Play Services missing"
 * checks a wholesale GmsCore patch must defeat never fire here.
 *
 * **Does NOT fix Google account login/linking**, which goes through
 * `androidx.credentials.CredentialManager`. The separate `fixgooglelogin` patch handles that path.
 *
 * Requires the official Morphe MicroG installed, signed in, with device registration enabled. Every
 * Morphe MicroG value comes from `MorpheMicrog`. Without the official Morphe MicroG,
 * each value is LINE's stock value, so backup behaves as on an unpatched re-signed build.
 *
 * Device-confirmed end to end (LINE 26.11.0 + Morphe MicroG 6.1.4, Android 16): picker, token grant and
 * a completed chat-history restore. Full investigation in `docs/line/resigning.md`.
 */
@Suppress("unused")
val gmsCoreAuthPatch = bytecodePatch(
    name = "[Fix] Restore chat backup sign-in via Morphe MicroG",
    description = "Makes Google Drive chat backup and restore work on a re-signed build, " +
        "through Morphe MicroG. Root Mount does not need it.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LINE)

    dependsOn(gmsCoreAuthManifestPatch, morpheMicrogCertSwitchPatch)

    extendWith("extensions/extension.mpe")

    execute {
        /**
         * Replace the string literal a fingerprint match loads with the value of a `MorpheMicrog`
         * getter, in the same register. The getter gives the Morphe MicroG value when the official
         * Morphe MicroG is installed, and LINE's stock value otherwise.
         *
         * Each call adds one instruction, so later matches in the same method move down. Call the
         * highest match index first.
         */
        fun Fingerprint.fromExtension(matchIndex: Int, getter: String) {
            val match = instructionMatches[matchIndex]
            val register = (match.instruction as OneRegisterInstruction).registerA
            method.replaceInstruction(
                match.index,
                "invoke-static { }, $MORPHE_MICROG_CLASS->$getter()Ljava/lang/String;",
            )
            method.addInstruction(match.index + 1, "move-result-object v$register")
        }

        // region account selection

        // Matches are, in program order: drive.appdata scope, allowable account type, picker
        // action, target package. The scope is only an anchor. The other three all move.
        AccountPickerIntentFingerprint.apply {
            fromExtension(3, "authPackage")
            fromExtension(2, "chooseAccountAction")
            fromExtension(1, "accountType")
        }

        // The name the picker returns is matched against AccountManager accounts of this type, and
        // GmsCore registers its accounts under its own type, so this moves with the picker.
        SelectedAccountNameFingerprint.fromExtension(0, "accountType")

        // ...but the type alone is not enough — this is what sent the first device test back to the
        // picker with no token ever requested. Since Android 8 an authenticator controls account
        // *visibility*: `getAccountsByType` returns only accounts the caller was granted, and
        // GmsCore grants that on its first `setAuthToken` — that is, after a token, which needs the
        // account to resolve first. The lookup returns empty, both fields stay null, LINE re-prompts.
        //
        // Break the circle by building the Account straight from the name the picker returned. The
        // search only ever existed to turn a name into an Account.
        //
        // Null AND empty string must branch into the original body, which clears the fields: LINE
        // calls this with "" when the backup screen opens before an account is chosen, and
        // `new Account("", type)` throws IllegalArgumentException. The original tolerated "" only
        // because a search for it matched nothing.
        SelectedAccountNameFingerprint.method.apply {
            val fields = implementation!!.instructions
                .filter { instruction -> instruction.opcode == Opcode.IPUT_OBJECT }
                .mapNotNull { instruction ->
                    (instruction as? ReferenceInstruction)?.reference as? FieldReference
                }

            val accountField = fields.first { it.type == "Landroid/accounts/Account;" }
            val nameField = fields.first { it.type == "Ljava/lang/String;" }

            addInstructionsWithLabels(
                0,
                """
                    if-eqz p1, :clear
                    invoke-virtual { p1 }, Ljava/lang/String;->length()I
                    move-result v0
                    if-eqz v0, :clear
                    new-instance v0, Landroid/accounts/Account;
                    invoke-static { }, $MORPHE_MICROG_CLASS->accountType()Ljava/lang/String;
                    move-result-object v1
                    invoke-direct { v0, p1, v1 }, Landroid/accounts/Account;-><init>(Ljava/lang/String;Ljava/lang/String;)V
                    iput-object v0, p0, ${accountField.definingClass}->${accountField.name}:${accountField.type}
                    iput-object p1, p0, ${nameField.definingClass}->${nameField.name}:${nameField.type}
                    return-void
                """,
                ExternalLabel("clear", getInstruction(0)),
            )
        }

        // endregion

        // region token fetch

        // GoogleAuthUtil re-wraps the name as `new Account(name, "com.google")` before the token
        // request, validating it against its own account-type allow-list first.
        AuthUtilAccountTypeFingerprint.fromExtension(1, "accountType")

        // ...and it binds the token service by explicit ComponentName, not by action — which is how
        // the request still reached real Play Services with every action redirected.
        //
        // Only the PACKAGE half moves. Morphe MicroG has its own applicationId but
        // keeps namespace `com.google.android.gms`, so its `<service android:name=".auth.GetToken">`
        // really is the class `com.google.android.gms.auth.GetToken` inside Morphe MicroG's
        // package. Rewriting the class name too binds a component that does not exist, and LINE
        // reports a generic access failure with nothing in the log.
        AuthUtilConstantsFingerprint.fromExtension(3, "authPackage")
        // The account-type allow-list in the same `<clinit>`. Match 2 comes after match 3, see
        // [fromExtension].
        AuthUtilConstantsFingerprint.fromExtension(2, "accountType")

        // endregion

        // region generic auth binder
        //
        // Not on the getToken path (that binds by ComponentName above), but it is the auth client
        // the rest of the GMS auth surface uses and was part of the device-confirmed build.
        // Retained for that reason. Trimming it is untested.

        /**
         * The obfuscated name of `BaseGmsClient.getStartServicePackage()`, found by walking up from
         * the auth client to whichever superclass returns the GMS package literal. Reading it off
         * the hierarchy instead of hardcoding `E` survives the name drifting between versions.
         */
        fun findPackageSupplierName(startClass: String): String {
            var current: String? = startClass
            while (current != null && !current.startsWith("Ljava/")) {
                val classDef = mutableClassDefBy(current)

                classDef.methods.forEach { method ->
                    if (method.returnType == "Ljava/lang/String;" && method.parameterTypes.isEmpty()) {
                        val returnsGmsPackage = method.implementation?.instructions?.any {
                            ((it as? ReferenceInstruction)?.reference as? StringReference)
                                ?.string == GMS_PACKAGE
                        } == true

                        if (returnsGmsPackage) return method.name
                    }
                }

                current = classDef.superclass
            }

            error("No GMS service-package supplier found above $startClass")
        }

        val authClass = AuthServiceActionFingerprint.method.definingClass
        val supplierName = findPackageSupplierName(authClass)

        AuthServiceActionFingerprint.fromExtension(0, "authServiceAction")

        // Override the package supplier on the auth client alone. The base class declares it
        // `public` (not `final`), so rewriting its literal would redirect EVERY GMS client in the
        // app — Maps, FCM, ML Kit, Pay — which is exactly what this patch avoids.
        val classDef = mutableClassDefBy(authClass)
        if (classDef.methods.any { it.name == supplierName && it.parameterTypes.isEmpty() }) {
            error("$authClass already declares $supplierName(); refusing to rewrite it")
        }

        val servicePackage = MutableMethod(
            ImmutableMethod(
                authClass,
                supplierName,
                emptyList(),
                "Ljava/lang/String;",
                AccessFlags.PUBLIC.value,
                null,
                null,
                // 2 registers: v0 scratch, v1 = p0 (this), so `this` is never clobbered.
                MutableMethodImplementation(2),
            ),
        )
        classDef.methods.add(servicePackage)
        servicePackage.addInstructions(
            0,
            """
                invoke-static { }, $MORPHE_MICROG_CLASS->authPackage()Ljava/lang/String;
                move-result-object v0
                return-object v0
            """,
        )

        // endregion
    }
}
