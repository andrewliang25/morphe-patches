# ProCCD

ProCCD - Digital Film Camera (`com.cerdillac.proccd`), by Lightcone. These docs map the code that the
ProCCD patches change. Each file covers one area:

| File | Area |
|---|---|
| [ads.md](ads.md) | AdMob banner and interstitial, the AppLovin mediation adapter |
| [telemetry.md](telemetry.md) | Firebase Analytics, Crashlytics, Sessions, Lightcone and Tencent reporting |
| [integrity.md](integrity.md) | The three start-up integrity gates: Java and two native checks |

## Version

| Version | versionCode | minSdk | Bundle |
|---|---|---|---|
| 5.5.0 | 140 | 24 | APKM: `base.apk` + 2 ABI splits (`arm64_v8a`, `armeabi_v7a`) + 7 density splits |

Source: `com.cerdillac.proccd_5.5.0-140_2arch_7dpi_…_apkmirror.com.apkm`. Extracted to
`work/apkm-extract-proccd-5.5.0/` and decompiled to `work/decompiled-proccd-5.5.0/{apktool,jadx}`
(gitignored). The code is in 6 dex files (`smali` to `smali_classes6`).

## Code layout

- App code is in `com.lightcone.ccdcamera.*`. Many class names stay (`BillingManager`,
  `CameraPurchaseManager`, the `model.*` classes), but most helpers are R8 top-level packages
  (`gi`, `ii`, `kw`, `qy`, `zy`, …). Their names drift between versions, so anchor on strings and
  kept class names.
- Lightcone libraries: `com.lightcone.ad`, `deviceinfo`, `crash`, `crashmonitor`, `googleanalysis`,
  `feedback`, `uninstall`. `com.gzy.network` holds only response models.
- Third-party SDKs: Google Mobile Ads (AdMob), AppLovin (as an AdMob mediation adapter only),
  Firebase (Analytics, Crashlytics, Sessions, Installations), Play Billing 8.3.0, MMKV, libpag.
- No Pairip, no Play Integrity, no SafetyNet.

## Integrity: the signature check

`zy.a` kills the process when the APK is re-signed or debuggable. A patched APK needs this check
removed, or it exits at start.

- `<clinit>` holds 5 allowed signing SHA-1 hashes (Base64). Anchor: `"eNKBXU2Mb8D89sxLHKEbThXrz/8="`.
  It also throws if a debugger is attached.
- `c(Context)V`: hashes `signatures[0]`. If the hash is not in the list, it calls
  `Process.killProcess` and `System.exit(0)`.
- `b(Context)V`: kills the process if the app is debuggable (`ApplicationInfo.flags & 2`).
- `a(Context)V` calls `b` then `c`. `e(Context,Z)V` → `f`/`g` → `a`. The only caller is `fi.a.b`
  (`zy.a.e(context, true)`), from `App` start-up.

### Native signature check (the second gate)

Removing the Java check is not enough. A second check is in native code, in
`lib/<abi>/libArmArchNewEncrypt.so` (exported symbol `_Z8checkSigP7_JNIEnv`, that is
`checkSig(JNIEnv*)`). It reads `signatures[0].hashCode()` and compares it against 9 hardcoded hashes.

On a re-signed APK the hash does not match, so `checkSig` returns 0. Then
`Java_com_lightcone_utils_EncryptShaderUtil_decryptPictureData` returns a 1-byte stub. Every encrypted
JSON config fails to load, the camera list is empty, and `App$c` calls `Process.killProcess`. This is
device-confirmed: the re-signed APK closes at start even with the Java check removed.

On a match, `checkSig` caches two globals (`googleAnalyzeCode`, `googleFlagCode`), does
`googleFlagCode -= 1`, and returns that non-zero value. Only `decryptPictureData` calls `checkSig`, and
it only tests zero against non-zero (`cbz w0, <stub>`). So a constant return of 1 is accepted.

`NativeSignatureCheckPatch.kt` overwrites the `checkSig` prologue in place with a return-1 stub, for
each shipped ABI. The stub is the same length as the bytes it replaces, so the file size does not
change:

| ABI | Machine | File offset | Original prologue | Stub |
|---|---|---|---|---|
| arm64-v8a | AArch64 | `0xc60` | `fd 7b bc a9 f8 5f 01 a9` | `20 00 80 52 c0 03 5f d6` (`mov w0,#1; ret`) |
| armeabi-v7a | ARM Thumb | `0x868` | `f0 b5 03 af 2d e9 00 0f` | `01 20 70 47` (`movs r0,#1; bx lr`) |

The patch reads the ELF itself (`.dynsym`/`.dynstr` for the symbol, `PT_LOAD` to map the symbol's
virtual address to a file offset, and it clears the ARM Thumb bit). It checks the original prologue
first, so a version bump that moves or rewrites the function fails the build instead of corrupting the
library. The native libraries ship compressed (`extractNativeLibs=true`), so a same-size overwrite
needs no change to alignment.

"Bypass signature check" `dependsOn` this native patch. So a Root Mount (module) build, which turns
"Bypass signature check" off, also skips the native patch and keeps the original libraries.

### Dead ends

- **`libdai.so`**: it has the `googleAnalyzeCode`/`googleFlagCode` symbols but no `checkSig` and no
  whitelist compare. It needs no patch.
- **Add our own certificate hash**: the hash list is in native `.rodata` and in the Java `<clinit>`.
  A re-sign uses a debug key whose hash is not stable between machines, so adding one hash does not
  give a general patch. The return-1 stub covers every signer.
- **A Java `PackageManager` proxy**: the native code reads `signatures[0]` through JNI, not through the
  patched Java path. A Java-side proxy does not reach it. The gate must be removed in the library.

## Premium

The VIP check is `BillingManager.t0()Z` (subscription state from MMKV key `item_gp_vip_state_1`, or a
debug flag), with 558 call sites. It is `return d || b` on two static booleans. Per-camera purchases
go through `BillingManager.q0(String)`. The ad gates read `t0()`, but the ads patch does not touch it
([ads.md](ads.md)).

"Unlock premium" makes `t0()` return true. Two places send the VIP state to Lightcone's AI server,
which gives AI quota by it. Both must send the real state: a forced `true` claims VIP for an account
that did not pay, and a forced `0` takes the quota from a real subscriber.

- `cq.e0` (`ServerMattingTaskRequest`, anchor `"ServerMattingTaskRequest(identity="`): the
  constructor's `vipType` (p4) is `t0() ? 1 : 0` at all 5 call sites in `servermatting.ui.b`.
- `ck.i$e`: the `isVip` provider that `ck.i.f` (anchor `"entry_gateway_provider_start"`) gives to the
  AI gateway `dq.a`. `dq.a$i` reads it for the channel check.

The patch adds `BillingManager.andrewIsRealPremium()Z` (`d | b`, with the two field references read
from `t0()` at patch time). The `cq.e0` constructor sets p4 from it, and `ck.i$e` calls it in place of
`t0()`.

Firebase events carry the premium state, so "Unlock premium" also depends on the internal Firebase
cut ([telemetry.md](telemetry.md)). Firebase stays off even when "Disable telemetry" is off.

### Resource CDN (static check)

Pro resources (effects, papers, templates, …) come from the CDN with no account check. A static check
of 5.5.0 shows:

- URL: `rx.a.u(Z,String)` = CDN base + gzy name + `/` + path, plus `?v=<version>` from `gzy/v.json`.
  The base is `src.guangzhuiyuan.com` (AWS), `res.guangzhuiyuan.cn` (Aliyun), or a host from
  `gzy/cdn2.json`. No uid, token, VIP flag or signature is in the URL.
- Headers: the downloaders (`fr.c`, `jy.a`, `my.c`) set only `User-Agent` = a random UUID +
  `" Xiaochaihu/1.0.20201228"`. Their OkHttp clients (`fr.g`, `iy.f` → `vy.d`, `my.c`) add the
  network interceptor `vy.a`, which adds `CLIENTID`, `DEVICEID` and other headers only for the two
  `appinference-*` hosts (`vy.b.f97821b`), not for the CDN. The `ACCESSTOKEN`/`SIGNATURE` interceptor
  `ai.a` is only on the API clients `ci.b` and `ci.f`.
- Body: the downloads are GET requests.

So the CDN cannot tell a premium download from a free one. A probe is not needed. A device run has
not confirmed it.

## Patch plan

| Patch | Default | Change | Doc |
|---|---|---|---|
| Bypass signature check | on | `zy.a`: each static `(Context)V` that calls `Process.killProcess` returns at once. Depends on the internal native patch below | this file |
| (internal) Native signature check | with its parent | Overwrites `checkSig` in `libArmArchNewEncrypt.so` with a return-1 stub, per ABI | this file |
| Remove ads | on | `gi.n.n()Z` returns false. Remove `AppLovinInitProvider` and `MobileAdsInitProvider` from the manifest | [ads.md](ads.md) |
| Disable telemetry | on | Device info upload, search report, PAG beacon, and the internal Firebase cut | [telemetry.md](telemetry.md) |
| Unlock premium | on | `t0()Z` returns true. The AI request and the AI gateway send the real VIP state. The internal Firebase cut | this file |
| (internal) Firebase cut | with its parent | `qy.a.c` returns at once. Manifest collection switches | [telemetry.md](telemetry.md) |
| Bypass unofficial check | on | Overwrites `checkDex` in `libVAV.so` with a pass stub, per ABI. Independent of the signature bypass; the module must also install the patched library | [integrity.md](integrity.md) |

"Bypass signature check" is a separate patch, so a Root Mount install can turn it off. The other
patches do not depend on it.
