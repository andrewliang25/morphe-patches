# ProCCD ads

How ProCCD 5.5.0 shows ads, and where the "Remove ads" patch cuts them. See [README.md](README.md)
for the other ProCCD docs.

## Formats

- AdMob adaptive banner, unit `ca-app-pub-1882112346230448/6232408848`.
- AdMob interstitial, unit `ca-app-pub-1882112346230448/7298968680`.
- No rewarded, app-open or native ads in app code. No feature is unlocked by watching an ad, so
  removing ads cannot block a feature.
- AppLovin is only an AdMob mediation adapter (`com.google.ads.mediation.applovin.*`). App code never
  calls it. The manifest `com.applovin.sdk.AppLovinInitProvider` (with `applovin.sdk.key`) starts the
  AppLovin SDK at process start, but it does not load ads. The patch removes this provider.
- The manifest `com.google.android.gms.ads.MobileAdsInitProvider` prepares the Google Mobile Ads SDK
  at process start, before the gate. The patch removes it too, so no ad SDK starts.
- `ki.b` (China CSJ banner) is an empty stub in the Play build. The Facebook placement ids in `hi.a`
  are never read.

## Global gate: `gi.n.n()Z` (AdManager)

Every ad path checks this one method:

```smali
.method public n()Z
    iget-object v0, p0, Lgi/n;->h:Lgi/o;
    invoke-interface {v0}, Lgi/o;->canRequestAds()Z
    move-result v0
    return v0
    :catch_0   # RuntimeException
    const-string v1, "AdManager"
    const-string v2, "Ad request gate failed"
    ...
    const/4 v0, 0x0
    return v0
```

When it returns false:

- `gi.n.V()` returns before `MobileAds.initialize`, so the SDK never starts.
- `ii.e.A()` (interstitial load, `InterstitialAd.load`) and `ii.e.D(Activity, ii.n)` (show) need
  `gi.n.o()` = `n()` && the interstitial gate, so no interstitial loads or shows.
- `ji.c.g()`/`h()`/`q()`/`r()` (BannerAdHandler, `AdView.loadAd`) return early. The banner container
  `R.id.layout_admob_banner_ad` is `wrap_content`, so an empty banner takes no space.

The fingerprint matches: returns `Z`, no parameters, `methodCall(Lgi/o;->canRequestAds()Z)` by interface
method name `canRequestAds` (kept), and the strings `"AdManager"` and `"Ad request gate failed"`. `ii.e.l()`
also logs `"Ad request gate failed"`, but with the tag `"AdmobManager"`, so `"AdManager"` separates them.

The gate lambdas behind `canRequestAds()` (`App.H(qe)`, `interstitial.a.D()`) read
`BillingManager.t0()`. The patch does not change them.

## Hosts and anchors

| Class | Role | Anchors |
|---|---|---|
| `gi.n` | AdManager: configuration, SDK init, gate | `"AdManager"`, `"Unable to initialize Mobile Ads"`, `"Interstitial request gate failed"` |
| `ii.e` | Interstitial load and show | `"AdmobManager"`, `"Interstitial load request failed"`, `"Interstitial show rejected mode="` |
| `ji.c` | Banner load | `"BannerAdHandler"`, `"Unable to load banner ad"`, `"Waiting for AdManager initialization"` |
| `com.lightcone.ccdcamera.interstitial.a` | Interstitial policy, called from Camera, Project, ProjectPreview, VlogFinish, CarouselHome, CarouselExport | `"captureEligibility"`, `"ads_page_show_times"` |
| `com.lightcone.ad.admob.banner.BannerAdFragmentActivity` / `BannerAdActivity` | Banner hosts (Album, Setting, Project, MediaSelect, …) | kept class names |

Start-up order: `App` calls `fi.a.a` (store configuration) → `fi.a.e` (`gi.n.R`, interstitial unit) →
`interstitial.a.L()`. After UMP consent, `App.G(qe)` → `fi.a.f` → `gi.n.U(gate)` → `V()`.
