package app.andrewliang.extension;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.SystemClock;
import android.util.Log;

import java.security.MessageDigest;

/**
 * Decides whether LINE can hand work to MicroG-RE.
 *
 * <p>Any app can use the package name {@code app.revanced.android.gms}. The patches give that app
 * Google tokens and, for maps, run its code inside LINE's process. So they use it only when it is
 * signed with the key of the official MicroG-RE releases. Get the value again with
 * {@code apksigner verify --print-certs} on a release APK from github.com/MorpheApp/MicroG-RE.
 *
 * <p>When MicroG-RE is missing or not trusted, every backup sign-in value goes back to LINE's
 * stock value, so LINE runs as if the patch were off. Do not mix the two sets: Play Services
 * throws a SecurityException for an {@code app.revanced} account, and LINE does not catch it.
 */
public final class MicrogRe {

    private MicrogRe() {}

    private static final String TAG = "AndrewMicrogRe";

    public static final String PACKAGE = "app.revanced.android.gms";
    private static final String GMS_PACKAGE = "com.google.android.gms";

    /** SHA-256 of the official MicroG-RE signing certificate (same from 6.1.4 to 7.5.0). */
    private static final String CERT_SHA256 =
            "0b6c9515afb195fac59601696ba0a7907a0b217ccf720b43148427ccf64343e7";

    static final String NOT_INSTALLED = "MicroG-RE is not installed.";
    static final String NOT_TRUSTED =
            "MicroG-RE is not trusted. Install the official release from GitHub.";

    /** One tap reaches several sites, so show the same message at most once in this time. */
    private static final long MESSAGE_GAP_MILLIS = 5_000L;
    private static String lastMessage;
    private static long lastMessageAt;

    /**
     * True when the official MicroG-RE is installed. False when the package is missing, is signed
     * with another key, or on any error. The first two cases log and show their own message.
     * With the "Check MicroG-RE certificate" switch off, any app with the package name is trusted.
     */
    public static boolean isTrusted() {
        try {
            Context context = currentApplication();
            if (context == null) return false;
            PackageManager packageManager = context.getPackageManager();
            PackageInfo info;
            try {
                info = packageManager.getPackageInfo(PACKAGE, PackageManager.GET_SIGNING_CERTIFICATES);
            } catch (PackageManager.NameNotFoundException e) {
                Log.i(TAG, "MicroG-RE is not installed.");
                tell(context, NOT_INSTALLED);
                return false;
            }
            if (!LineSettings.checkMicrogCert()) {
                Log.i(TAG, "The certificate check is off. Using " + PACKAGE + " without it.");
                return true;
            }
            byte[] official = hexToBytes(CERT_SHA256);
            if (!packageManager.hasSigningCertificate(PACKAGE, official, PackageManager.CERT_INPUT_SHA256)
                    && !hasOfficialCert(info.signingInfo, official)) {
                Log.w(TAG, PACKAGE + " is installed, but its certificate is not the one of the"
                        + " official MicroG-RE release. Install MicroG-RE from"
                        + " github.com/MorpheApp/MicroG-RE.");
                tell(context, NOT_TRUSTED);
                return false;
            }
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "Could not check MicroG-RE.", t);
            return false;
        }
    }

    /**
     * True when one of the certificates from {@code getPackageInfo} is the official one. A rotated
     * key counts, as with {@code hasSigningCertificate}.
     *
     * <p>Only a fallback for an app clone (Samsung Dual Messenger). There {@code hasSigningCertificate}
     * returns false, because MicroG-RE is not installed for the clone's user, but the clone still
     * finds MicroG-RE through {@code getPackageInfo}. Do not check this first: on a phone with
     * signature spoofing, {@code getPackageInfo} gives the fake Google certificate of MicroG-RE.
     */
    private static boolean hasOfficialCert(SigningInfo signingInfo, byte[] official) throws Exception {
        Signature[] signers = signingInfo == null ? null
                : signingInfo.hasMultipleSigners() ? signingInfo.getApkContentsSigners()
                : signingInfo.getSigningCertificateHistory();
        if (signers == null || signers.length == 0) {
            Log.w(TAG, "Android gave no certificate for " + PACKAGE + ".");
            return false;
        }
        for (Signature signer : signers) {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(signer.toByteArray());
            if (MessageDigest.isEqual(official, digest)) return true;
        }
        return false;
    }

    /** The package of the backup account picker and the token service. */
    public static String authPackage() {
        return isTrusted() ? PACKAGE : GMS_PACKAGE;
    }

    /** The account type of the backup account. */
    public static String accountType() {
        return isTrusted() ? "app.revanced" : "com.google";
    }

    /** The action of the backup account picker. */
    public static String chooseAccountAction() {
        return authPackage() + ".common.account.CHOOSE_ACCOUNT";
    }

    /** The action of the auth service. */
    public static String authServiceAction() {
        return authPackage() + ".auth.service.START";
    }

    private static void tell(Context context, String english) {
        synchronized (MicrogRe.class) {
            long now = SystemClock.elapsedRealtime();
            if (english.equals(lastMessage) && now - lastMessageAt < MESSAGE_GAP_MILLIS) return;
            lastMessage = english;
            lastMessageAt = now;
        }
        Feedback.show(context, LineStrings.get(context, english), true);
    }

    static Context currentApplication() {
        try {
            Object application = Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication")
                    .invoke(null);
            return application instanceof Context ? (Context) application : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static byte[] hexToBytes(String hex) {
        byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return bytes;
    }
}
