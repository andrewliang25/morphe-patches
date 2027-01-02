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
 * Decides whether LINE can hand work to Morphe MicroG.
 *
 * <p>Any app can use a Morphe MicroG package name. The patches give that app Google tokens and, for
 * maps, run its code inside LINE's process. So they use it only when it is signed with the key of
 * the official Morphe MicroG releases. Get the value again with
 * {@code apksigner verify --print-certs} on a release APK from github.com/MorpheApp/morphe-microg.
 *
 * <p>When Morphe MicroG is missing or not trusted, every backup sign-in value goes back to LINE's
 * stock value, so LINE runs as if the patch were off. Do not mix the two sets: Play Services
 * throws a SecurityException for a Morphe MicroG account, and LINE does not catch it.
 */
public final class MorpheMicrog {

    private MorpheMicrog() {}

    private static final String TAG = "AndrewMicrog";

    /**
     * The base names of Morphe MicroG, in the order to try them: 8.0.0 and later, then 7.x. The base
     * name is also the account type, and the package and the actions start with it.
     */
    private static final String[] BASE_NAMES = {"app.morphe", "app.revanced"};
    private static final String PACKAGE_SUFFIX = ".android.gms";

    /**
     * The base name in use. It stays the same until LINE closes, because LINE reads some values
     * only once, and values of two Morphe MicroG versions must not mix.
     */
    private static String baseName;

    private static final String GMS_PACKAGE = "com.google.android.gms";

    /** SHA-256 of the official Morphe MicroG signing certificate (same from 6.1.4 to 8.0.1). */
    private static final String CERT_SHA256 =
            "0b6c9515afb195fac59601696ba0a7907a0b217ccf720b43148427ccf64343e7";

    static final String NOT_INSTALLED = "Morphe MicroG is not installed.";
    static final String NOT_TRUSTED =
            "Morphe MicroG is not trusted. Install the official release from GitHub.";

    /** One tap reaches several sites, so show the same message at most once in this time. */
    private static final long MESSAGE_GAP_MILLIS = 5_000L;
    private static String lastMessage;
    private static long lastMessageAt;

    /**
     * True when the official Morphe MicroG is installed. False when the package is missing, is signed
     * with another key, or on any error. The first two cases log and show their own message.
     * With the "Check Morphe MicroG certificate" switch off, any app with a package name of Morphe MicroG
     * is trusted.
     */
    public static synchronized boolean isTrusted() {
        try {
            Context context = currentApplication();
            if (context == null) return false;
            PackageManager packageManager = context.getPackageManager();
            boolean installed = false;
            for (String base : baseName != null ? new String[] {baseName} : BASE_NAMES) {
                String name = base + PACKAGE_SUFFIX;
                PackageInfo info;
                try {
                    info = packageManager.getPackageInfo(name, PackageManager.GET_SIGNING_CERTIFICATES);
                } catch (PackageManager.NameNotFoundException e) {
                    continue;
                }
                installed = true;
                if (isAccepted(packageManager, name, info)) {
                    baseName = base;
                    return true;
                }
            }
            if (!installed) Log.i(TAG, "Morphe MicroG is not installed.");
            tell(context, installed ? NOT_TRUSTED : NOT_INSTALLED);
            return false;
        } catch (Throwable t) {
            Log.w(TAG, "Could not check Morphe MicroG.", t);
            return false;
        }
    }

    private static boolean isAccepted(PackageManager packageManager, String name, PackageInfo info)
            throws Exception {
        if (!LineSettings.checkMicrogCert()) {
            Log.i(TAG, "The certificate check is off. Using " + name + " without it.");
            return true;
        }
        byte[] official = hexToBytes(CERT_SHA256);
        if (packageManager.hasSigningCertificate(name, official, PackageManager.CERT_INPUT_SHA256)
                || hasOfficialCert(name, info.signingInfo, official)) {
            return true;
        }
        Log.w(TAG, name + " is installed, but its certificate is not the one of the official"
                + " Morphe MicroG release. Install Morphe MicroG from github.com/MorpheApp/morphe-microg.");
        return false;
    }

    /**
     * True when one of the certificates from {@code getPackageInfo} is the official one. A rotated
     * key counts, as with {@code hasSigningCertificate}.
     *
     * <p>Only a fallback for an app clone (Samsung Dual Messenger). There {@code hasSigningCertificate}
     * returns false, because Morphe MicroG is not installed for the clone's user, but the clone still
     * finds Morphe MicroG through {@code getPackageInfo}. Do not check this first: on a phone with
     * signature spoofing, {@code getPackageInfo} gives the fake Google certificate of Morphe MicroG.
     */
    private static boolean hasOfficialCert(String name, SigningInfo signingInfo, byte[] official)
            throws Exception {
        Signature[] signers = signingInfo == null ? null
                : signingInfo.hasMultipleSigners() ? signingInfo.getApkContentsSigners()
                : signingInfo.getSigningCertificateHistory();
        if (signers == null || signers.length == 0) {
            Log.w(TAG, "Android gave no certificate for " + name + ".");
            return false;
        }
        for (Signature signer : signers) {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(signer.toByteArray());
            if (MessageDigest.isEqual(official, digest)) return true;
        }
        return false;
    }

    /** The package of the Morphe MicroG in use. Call it only after {@link #isTrusted} returned true. */
    static synchronized String packageName() {
        return baseName + PACKAGE_SUFFIX;
    }

    /** The package of the backup account picker and the token service. */
    public static String authPackage() {
        return isTrusted() ? packageName() : GMS_PACKAGE;
    }

    /** The account type of the backup account. */
    public static synchronized String accountType() {
        return isTrusted() ? baseName : "com.google";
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
        synchronized (MorpheMicrog.class) {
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
