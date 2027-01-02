# 🧩 Andrew's Patches

English | [繁體中文](README.zh-TW.md) | [日本語](README.ja-JP.md) | [ไทย](README.th-TH.md) | [Bahasa Indonesia](README.id-ID.md)

Morphe patches for LINE.

## ❓ About

These are [Morphe](https://github.com/MorpheApp) patches for [LINE](https://line.me)
(`jp.naver.line.android`). Apply them with the Morphe CLI or Morphe Manager to build a modified APK.

> 💡 **Do not want to build it yourself?** Download ready-made patched apps from
> [andrewliang25/patched-apps](https://github.com/andrewliang25/patched-apps/releases).

> This project has no connection to the Morphe open source project, LINE, LY Corporation,
> Facebook, or Meta. They do not endorse it and did not write it.

## 🩹 Patches list

<!-- PATCHES_START EXPANDED -->
> **[v5.1.1-dev.1](https://github.com/andrewliang25/morphe-patches/releases/tag/v5.1.1-dev.1)**&nbsp;&nbsp;•&nbsp;&nbsp;`dev`&nbsp;&nbsp;•&nbsp;&nbsp;47 patches total
<details open>
<summary>📦 ProCCD&nbsp;&nbsp;•&nbsp;&nbsp;5 patches</summary>
<br>

**🎯 Supported versions:**

| 5.5.0 |
| :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Bypass signature check](#bypass-signature-check) | Stops the app from closing at start-up on a re-signed (standalone) install. Turn this off for a Root Mount (module) install, which keeps the original signature. |  |
| [Bypass unofficial check](#bypass-unofficial-check) | Stops the app from showing the "unofficial version" warning when its code is patched. The check runs on both a re-signed install and a Root Mount (module) install. |  |
| [Disable telemetry](#disable-telemetry) | Stops usage events, crash reports, the device info upload and the search text report. Downloads, purchases and AI features keep working. |  |
| [Remove ads](#remove-ads) | Removes the banner and full-screen ads. The ad SDKs do not start. |  |
| [Unlock premium](#unlock-premium) | Unlocks the premium features. The in-app purchase flow is not needed. |  |

</details>

<details open>
<summary>📦 LINE&nbsp;&nbsp;•&nbsp;&nbsp;42 patches</summary>
<br>

**🎯 Supported versions:**

| 26.19.0 | 26.19.2 | 26.20.0 |
| :---: | :---: | :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [[Ad] Hide ad views](#ad-hide-ad-views) | Hides LINE display ads: the LINE Ads banners, the Smart Channel banner in the chat list and Google AdManager ads. |  |
| [[Ad] Remove banner ads](#ad-remove-banner-ads) | Stops LINE from loading the Smart Channel banner ads. |  |
| [[Call] Auto-record calls](#call-auto-record-calls) | Starts recording a 1-to-1 call as soon as it connects. Turn on call recording in Settings > LINE Labs first. Recording without consent is illegal in some places. |  |
| [[Call] Record calls without notifying](#call-record-calls-without-notifying) | The other person in a 1-to-1 call sees no recording banner and hears no announcement. Recording without consent is illegal in some places. |  |
| [[Call] Remove recording time limit](#call-remove-recording-time-limit) | Records a call until it ends. LINE stops voice recordings after 60 minutes and video recordings after 20 or 50 minutes. |  |
| [[Call] Save recordings to device](#call-save-recordings-to-device) | Saves each call recording to the Movies/LINE folder on your phone instead of sharing it to Keep Memo, which refuses files over 1 GB. |  |
| [[Chat] Hide AI Friends button](#chat-hide-ai-friends-button) | Removes the AI Friends button from the Chats tab header. The Album button shows in its place. |  |
| [[Chat] Hide Events button](#chat-hide-events-button) | Removes the "Events" row from the menu in a chat room. |  |
| [[Chat] Hide LINE GIFT button](#chat-hide-line-gift-button) | Removes the LINE GIFT tile from the + attach menu in a chat room. |  |
| [[Chat] Hide Transfer button](#chat-hide-transfer-button) | Removes the Transfer (LINE Pay) tile from the + attach menu in a chat room. |  |
| [[Chat] Hide attach menu extra tools](#chat-hide-attach-menu-extra-tools) | Removes the server-provided tools (Poll, Schedule and more) from the + menu in a chat. Built-in tiles stay. |  |
| [[Chat] Hide calendar buttons](#chat-hide-calendar-buttons) | Removes every LINE Calendar button: in the Chats tab, the chat toolbar and menus, and the Home tab. |  |
| [[Chat] Hide community button](#chat-hide-community-button) | Removes the community (OpenChat) button from the top of the Chats tab header. |  |
| [[Chat] Hide tips under messages](#chat-hide-tips-under-messages) | Hides the "CHECK" tips under some messages, such as a received video. |  |
| [[Chat] Keep chats unread](#chat-keep-chats-unread) | When you open a chat, LINE does not mark it read or send a read receipt. "Mark as read" still works. |  |
| [[Chat] Keep unsent messages](#chat-keep-unsent-messages) | Keeps messages that others unsend in 1:1 and group chats, with a red "Unsent" label next to the time. OpenChat is not covered. |  |
| [[Chat] Show recent messages in notifications](#chat-show-recent-messages-in-notifications) | The notification of a chat shows its last 8 messages, and in a group the sender of each one, under the picture of the group. LINE shows only the newest message. A sticker shows as a picture. The buttons of the notification stay. Calls and other notifications do not change. |  |
| [[Chat] Show who read messages](#chat-show-who-read-messages) | Adds "Read by" to the long-press menu of a message in groups. It lists the members who read the message. |  |
| [[Fix] Restore Google login via Morphe MicroG](#fix-restore-google-login-via-morphe-microg) | Makes "Continue with Google" work on a re-signed build, through Morphe MicroG. Root Mount does not need it. |  |
| [[Fix] Restore biometric login](#fix-restore-biometric-login) | Biometric login can be linked again on a re-signed build. A Root Mount install does not need this patch. |  |
| [[Fix] Restore chat backup sign-in via Morphe MicroG](#fix-restore-chat-backup-sign-in-via-morphe-microg) | Makes Google Drive chat backup and restore work on a re-signed build, through Morphe MicroG. Root Mount does not need it. |  |
| [[Fix] Restore location maps via Morphe MicroG](#fix-restore-location-maps-via-morphe-microg) | Shows maps again on a re-signed build, with OpenFreeMap tiles. It needs Morphe MicroG 7.0.0 or later. Root Mount does not need it. |  |
| [[Fix] Restore push notifications](#fix-restore-push-notifications) | When LINE is fully closed, push notifications work again on a re-signed build. LINE also gets its Firebase Remote Config again. A Root Mount install does not need this patch. |  |
| [[General] Andrew's Patch Setting](#general-andrew-s-patch-setting) | Adds "Andrew's Patch Setting" to LINE Settings, below "Profile". There you can turn some patches on or off without patching again, and see the credits and licenses. |  |
| [[General] Block analytics](#general-block-analytics) | Stops LINE from sending usage events to its analytics service, such as the screens you open and the buttons you tap. Crash reports are not changed. |  |
| [[General] Custom font](#general-custom-font) | Adds a button to LINE's Font page to use a font file from your device. The page then no longer loads LINE's font list from the server. |  |
| [[General] Enable themes on sub devices](#general-enable-themes-on-sub-devices) | Lets a sub device (a tablet or second phone logged in to the same account) use themes and the Black theme in dark mode. Hides the Theme Shop button there, because LINE does not open the shop on a sub device. |  |
| [[General] Hide Agent i buttons](#general-hide-agent-i-buttons) | Removes Agent i from the Home header, the search bar, the Wallet tab header and Settings, and hides Agent i in chats permanently, with its "Show Agent i in chat" switch in the + menu. |  |
| [[General] Hide LINE AI image editing](#general-hide-line-ai-image-editing) | Removes the LINE AI image editing buttons: "AI Edit" in the message long-press menu, the button next to an image message, and the button in the chat, album, Note and profile photo viewers. The normal photo editor stays. |  |
| [[General] Hide new item badges](#general-hide-new-item-badges) | Hides the green dots and N badges that mark new items, on header buttons, tabs, menus, lists and settings rows. Unread message counts do not change. |  |
| [[General] Open links in external browser](#general-open-links-in-external-browser) | Opens web links in your default browser instead of LINE's in-app browser. LIFF mini-apps and LINE links stay in LINE. |  |
| [[General] Redirect LINE Pay](#general-redirect-line-pay) | Opens LINE Pay in the standalone LINE Pay app, so the integrity check that fails on a re-signed build never runs. |  |
| [[General] Trust user-installed CAs](#general-trust-user-installed-cas) | Makes LINE trust certificate authorities you install, so your own HTTPS proxy can read LIFF and mini-app web traffic. Bank and LINE Pay stay pinned. For debugging. Off by default. |  |
| [[Home] Hide Home content feed](#home-hide-home-content-feed) | Removes the content feed below the friends list on the Home tab: LINE NEWS, official account posts and rankings. |  |
| [[Home] Hide Home modules](#home-hide-home-modules) | Hides the recommended content, hot-topics and ad modules on the Home tab. |  |
| [[Premium] Disable LINE Premium](#premium-disable-line-premium) | Hides all LINE Premium upsells, badges and pages. It unlocks nothing, because the server enforces Premium. |  |
| [[Premium] Hide premium unsend upsells](#premium-hide-premium-unsend-upsells) | Removes the Premium unsend upsells that "Disable LINE Premium" leaves. Ordinary unsend still works. |  |
| [[Premium] Unlock app icons](#premium-unlock-app-icons) | Lets you use every app icon, including Premium and old collaboration icons. The App icon page stays in Settings even with "Disable LINE Premium" on. |  |
| [[Tab] Hide LINE TODAY tab](#tab-hide-line-today-tab) | Removes the LINE TODAY (News) tab from the bottom bar. |  |
| [[Tab] Hide OpenChat tab](#tab-hide-openchat-tab) | Removes the OpenChat tab from the bottom bar. |  |
| [[Tab] Hide Shopping tab](#tab-hide-shopping-tab) | Removes the Shopping tab from the bottom bar, including Discover (逛逛) in Taiwan. |  |
| [[Tab] Hide Wallet tab](#tab-hide-wallet-tab) | Removes the Wallet (LINE Pay) tab from the bottom bar. |  |

</details>

<!-- PATCHES_END -->

#### How to use these patches

Click here to add these patches to Morphe: https://morphe.software/add-source?github=andrewliang25/morphe-patches

Or add this repository URL as a patch source in Morphe: https://github.com/andrewliang25/morphe-patches

#### Change patches in the app

With the "[General] Andrew's Patch Setting" patch, you can turn most patches on or off without
patching again. In LINE, open **Settings**, then **Andrew's Patch Setting** below **Profile**.

Some changes show only after the app restarts. The screen then shows a button to restart it. A patch
that you did not include in the build has no switch.

## 🗄️ Discontinued patches

These patches are no longer in this bundle. To patch an app version that they supported, use the
last release that has them.

| App | Last release | Last supported app version | Successor |
|---|---|---|---|
| Facebook | [v4.5.0](https://github.com/andrewliang25/morphe-patches/releases/tag/v4.5.0) | 577.0.0.50.72 | [SysAdminDoc/HushFacebook](https://github.com/SysAdminDoc/HushFacebook): updates, support for newer Facebook versions, and new features |

## 🛠️ Building

To build Andrew's Patches, follow the instructions in the
[Morphe documentation](https://github.com/MorpheApp/morphe-documentation).

## ⚠️ Known limitations

### LINE: some merchants do not accept LINE Pay

**What:** At some merchants, a LINE Pay payment opens the standalone **LINE Pay** app, which shows
an error ([#161](https://github.com/andrewliang25/morphe-patches/issues/161), [#220](https://github.com/andrewliang25/morphe-patches/issues/220)).

**Why:** *[General] Redirect LINE Pay* sends payments to the standalone app, because LINE Pay inside
a modified LINE fails its integrity check. Some merchants accept payments only from inside LINE. The
patches do not touch payment code, because that risks a ban.

**Workaround:** pay in a different way at these merchants.

### LINE: Google passkeys do not work (re-signed builds)

**What:** On a patched (Standard) build, you cannot sign in with a passkey or create one
([#256](https://github.com/andrewliang25/morphe-patches/issues/256)).

**Why:** Google Play Services allows passkeys only for LINE's original signature. A patch cannot
change this, and Morphe MicroG does not help.

**Workaround:** use a **Root Mount** install, or sign in with your phone number and password or a
QR code.

### LINE: Google sign-in, chat backup and maps need the official Morphe MicroG

**What:** *Restore Google login*, *Restore chat backup sign-in* and *Restore location maps* do
nothing when another app uses a Morphe MicroG package name (`app.morphe.android.gms` for 8.0 and later,
`app.revanced.android.gms` for 7.x), for example the old ReVanced GmsCore.

**Why:** These patches send Google tokens to Morphe MicroG, and maps run its code inside LINE. So they
use it only when its signing certificate is the one of the official release.

**Workaround:** install Morphe MicroG (named MicroG-RE before 8.0) from its [official releases](https://github.com/MorpheApp/morphe-microg/releases).
Open it once before you use LINE.
If LINE says that the official release is not trusted, turn off **Check Morphe MicroG certificate** in
**Andrew's Patch Setting**. Do this only with the official release installed.

## 🙏 Special thanks

- [@f870103](https://github.com/f870103) — lent a LINE account for tests, and found the redirect URL of the LINE Pay app.
- [@uta-a](https://github.com/uta-a) — the Google login fix, the official Morphe MicroG certificate check, some Agent i entries of "Hide Agent i buttons" and "Show who read messages" take their idea from [linimal](https://github.com/uta-a/linimal).
- [@Sidepeekapp](https://github.com/Sidepeekapp) — "Show recent messages in notifications" is adapted from [Sidepeek](https://github.com/Sidepeekapp/Sidepeek) (GPL-3.0).

## ⭐ Star history

<a href="https://www.star-history.com/?repos=andrewliang25%2Fmorphe-patches&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=andrewliang25/morphe-patches&type=date&theme=dark&legend=top-left&sealed_token=bcBbvce_G1Ww6apQwWC74HNf7mWANZkAaRZC-jk1TFjdlCjsmb6zKtbPBByRyJB45-ZldU6RwekQ_WAKV_L62P8tuslW7Q6a39UdAaFAxan0cj5UX8WxgG3DwF68QJZq5GmmKaDE-njntBl3WJLxf6_jMvUI7Tq2ap83khC5cDb_Y12NL8p271Sk3fSN" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=andrewliang25/morphe-patches&type=date&legend=top-left&sealed_token=bcBbvce_G1Ww6apQwWC74HNf7mWANZkAaRZC-jk1TFjdlCjsmb6zKtbPBByRyJB45-ZldU6RwekQ_WAKV_L62P8tuslW7Q6a39UdAaFAxan0cj5UX8WxgG3DwF68QJZq5GmmKaDE-njntBl3WJLxf6_jMvUI7Tq2ap83khC5cDb_Y12NL8p271Sk3fSN" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=andrewliang25/morphe-patches&type=date&legend=top-left&sealed_token=bcBbvce_G1Ww6apQwWC74HNf7mWANZkAaRZC-jk1TFjdlCjsmb6zKtbPBByRyJB45-ZldU6RwekQ_WAKV_L62P8tuslW7Q6a39UdAaFAxan0cj5UX8WxgG3DwF68QJZq5GmmKaDE-njntBl3WJLxf6_jMvUI7Tq2ap83khC5cDb_Y12NL8p271Sk3fSN" />
 </picture>
</a>

## 📜 License

Andrew's Patches are licensed under the [GNU General Public License v3.0](LICENSE)
