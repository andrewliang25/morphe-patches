# ProCCD telemetry

Where ProCCD 5.5.0 sends analytics and reports, and where the "Disable telemetry" patch cuts them.
See [README.md](README.md) for the other ProCCD docs.

No AppsFlyer, Adjust, Facebook, Branch, Umeng or Sensors SDK. `com.bytedance` is only `shadowhook`,
and `com.tencent` is only `mmkv`.

## App events → Firebase Analytics

The Firebase cut (this section and the next) is a nameless internal patch, `firebaseCollectionPatch`
in `proccd/shared/`. "Disable telemetry" and "Unlock premium" both depend on it, so it applies once
when both are on. It sets a switch that is already in the manifest, so a key never appears twice.

- Front wrapper `kw.m0` (2283 calls to `d(String,String,String)V`, 375 to `g(…,Map)V`, and more).
  Most end in `m0.h(String,String,String,Z,Map)V`, which maps a category to an event name
  (`"ccd_gp_action"`, `"ccd_gp_pay"`, `"ccd_gp_resource2"`, …) and calls `qy.b.f`.
  `m0.H()` calls `qy.b.f("ccd_gp_detailres", …)` directly.
- `qy.b.d`/`f` also feed the local debug recorder (`googleanalysis.debug`, off unless
  `debug.a.f43859a`), then call `qy.a`.
- The sink `qy.a.c(String,String,String,String,Map)V` is the only app call to
  `FirebaseAnalytics.a(String,Bundle)` (`logEvent`). Anchors: `"ccd_gp_paytest_flow"` (also in
  `manager.xa`, so pair it with the `FirebaseAnalytics` call), `"trial_switch"`, `"textdraw_color"`.
- Patch: `qy.a.c` returns at once. Nothing reads a result.

## Firebase SDK switches (manifest)

App code never calls `setAnalyticsCollectionEnabled` or `setCrashlyticsCollectionEnabled`. Firebase
starts through `FirebaseInitProvider`. There is no Remote Config and no FCM. Add these
`<meta-data>` to `<application>`:

| Key | Value | Effect |
|---|---|---|
| `firebase_analytics_collection_deactivated` | `true` | Hard off for Analytics, also AdMob's measurement path |
| `google_analytics_adid_collection_enabled` | `false` | No advertising id |
| `firebase_crashlytics_collection_enabled` | `false` | No crash reports |
| `firebase_sessions_enabled` | `false` | No session events |

Keep the components and their registrars. Removing a registrar can break dependency resolution.

## Lightcone server reports

Telemetry and functional APIs share the host `appinference-distribute2.guangzhuiyuan.com`, so cut by
method, never by host.

| Report | Sender | Patch |
|---|---|---|
| Device info, once: POST `…/instrace/deviceInfo/v3/add`, then SP flag `"SP_SEND_DEVICE_INFO"` (prefs `"DeviceInfo"`) | `ey.b.a(Context)V` (anchor `"SP_SEND_DEVICE_INFO"`). Transport `com.lightcone.deviceinfo.http.a.d` | `ey.b.a` returns at once. `ey.b.c()` (CPU rank, used by the app) is separate |
| Search text: POST `…/instrace/proccd/searchResult` (`userId`, `searchContent`, time zone, language) | `ri.c.a(ProccdSearchResultRequest, Continuation)Object` (kept parameter class. `"/proccd/searchResult"` is in `ri.c.<init>`) | Return `new ProccdSearchResultResponse(100, "")` at once. The caller (`us.h5`, `"CarouselSearchReport"`) only logs it |
| Tencent PAG SDK beacon: POST `https://otheve.beacon.qq.com/analytics/v2_upload`, about monthly | `y70.e.b(String,String,String,String)Z` (anchor: the URL) | Return false |

Keep these (functional):

| Host / path | Serves |
|---|---|
| `…/auc` | Access token |
| `…/notification`, `purchaseNotify` | Purchase notify |
| `…/notice`, `…/gateway` | Notices |
| `…/feedback/guest/*` | Feedback the user sends |
| `…/transaction/time` | Server time |
| `/api/aigc/proccd/removebg/*` | AI background removal |
| `dispatch.guangzhuiyuan.com`, `resdispatch.guangzhuiyuan.cn`, `res.guangzhuiyuan.cn`, `src.guangzhuiyuan.com` | Configuration and resource CDN |

## Local only (no patch)

`com.lightcone.crash`, `crashmonitor`, `googleanalysis.debug` and `ccdcamera.eventrecord` write to
local Room databases and do not upload. `com.gzydl.labdeviceinfo.LabDeviceModel` is not referenced.
