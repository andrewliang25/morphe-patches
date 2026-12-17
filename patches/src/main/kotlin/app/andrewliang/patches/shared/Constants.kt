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
     * 26.16.0 needs Android 11 (API 30), so it is the version for Android 11 and 12. 26.17.1 and
     * 26.18.2 need Android 12L (API 32). Every fingerprint must match all supported versions, so
     * anchor only on names R8 keeps.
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
                version = "26.16.0",
                versionCode = 261600106,
                minSdk = 30,
            ),
            AppTarget(
                version = "26.17.1",
                versionCode = 261710173,
                minSdk = 32,
            ),
            AppTarget(
                version = "26.18.2",
                versionCode = 261820153,
                minSdk = 32,
            ),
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
        ),
    )

    /** VOOM exists up to 26.18.2: 26.19.0 removed its tab and activities. */
    val COMPATIBILITY_LINE_VOOM = Compatibility(
        name = COMPATIBILITY_LINE.name!!,
        packageName = COMPATIBILITY_LINE.packageName!!,
        apkFileType = COMPATIBILITY_LINE.apkFileType,
        appIconColor = COMPATIBILITY_LINE.appIconColor,
        targets = COMPATIBILITY_LINE.targets.filter { it.version!! < "26.19.0" },
    )
}
