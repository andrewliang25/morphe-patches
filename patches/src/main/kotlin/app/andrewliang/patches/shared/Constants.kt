package app.andrewliang.patches.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    /**
     * LINE messenger (jp.naver.line.android).
     *
     * LINE ships as a split app bundle, so it uses [ApkFileType.APKM].
     * Pin the exact version the patches were developed and confirmed against.
     * Add a new version to this list after you verify it.
     *
     * 26.19.0, 26.19.2 and 26.20.0 need Android 11 (API 30). Every fingerprint must match all supported
     * versions, so anchor only on names R8 keeps.
     * Keep targets sorted in ascending version order (oldest to newest).
     *
     * Pin the versionCode of the tested build. All splits of a LINE bundle (every ABI and
     * density) share one versionCode, so the single-`Int` form applies it to every ABI. Read it
     * from `base.apk` (`aapt2 dump badging`).
     */
    val COMPATIBILITY_LINE = Compatibility(
        name = "LINE",
        packageName = "jp.naver.line.android",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x06C755, // LINE brand green.
        targets = listOf(
            AppTarget(
                version = "26.19.0",
                versionCode = 261900178,
                minSdk = 30,
            ),
            AppTarget(
                version = "26.19.2",
                versionCode = 261920183,
                minSdk = 30,
            ),
            AppTarget(
                version = "26.20.0",
                versionCode = 262000117,
                minSdk = 30,
            ),
        ),
    )

    /**
     * ProCCD - Digital Film Camera (com.cerdillac.proccd), by Lightcone.
     *
     * ProCCD ships as a split app bundle, so it uses [ApkFileType.APKM]. All splits share one
     * versionCode. Keep targets sorted in ascending version order (oldest to newest).
     */
    val COMPATIBILITY_PROCCD = Compatibility(
        name = "ProCCD",
        packageName = "com.cerdillac.proccd",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x748088, // ProCCD accent grey.
        targets = listOf(
            AppTarget(
                version = "5.5.0",
                versionCode = 140,
                minSdk = 24,
            ),
        ),
    )
}
