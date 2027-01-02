# 🧩 Andrew's Patches

[English](README.md) | 繁體中文 | [日本語](README.ja-JP.md) | [ไทย](README.th-TH.md) | [Bahasa Indonesia](README.id-ID.md)

適用於 LINE 的 Morphe 修補程式。

## ❓ 關於

這是一套適用於 [LINE](https://line.me)（`jp.naver.line.android`）的
[Morphe](https://github.com/MorpheApp) 修補程式。請使用 Morphe CLI 或
Morphe Manager 套用，產生修改過的 APK。

> 💡 **不想自己建置？** 可以到
> [andrewliang25/patched-apps](https://github.com/andrewliang25/patched-apps/releases) 下載已修補的應用程式。

> 本專案與 Morphe 開源專案、LINE、LY Corporation、Facebook 及 Meta 皆無關係。上述各方並未認可本專案，
> 也未參與撰寫。

## 🩹 修補程式清單

修補程式的說明由程式自動產生並翻譯。修補程式的名稱維持英文。

<!-- PATCHES_START EXPANDED -->
> **[v5.1.1-dev.1](https://github.com/andrewliang25/morphe-patches/releases/tag/v5.1.1-dev.1)**&nbsp;&nbsp;•&nbsp;&nbsp;`dev`&nbsp;&nbsp;•&nbsp;&nbsp;共 47 個修補
<details open>
<summary>📦 ProCCD&nbsp;&nbsp;•&nbsp;&nbsp;5 個修補</summary>
<br>

**🎯 支援版本:**

| 5.5.0 |
| :---: |

| 💊&nbsp;修補 | 📜&nbsp;說明 | ⚙️&nbsp;選項 |
|----------|----------------|-----------|
| [Bypass signature check](#bypass-signature-check) | 防止 App 在重新簽署（獨立安裝）的版本啟動時自動關閉。使用 Root Mount（模組）安裝時請關閉此項，因為它保留原始簽章。 |  |
| [Bypass unofficial check](#bypass-unofficial-check) | 阻止 App 在程式碼被修改時顯示「非官方版本」警告。此檢查在重新簽署（獨立）安裝與 Root Mount（模組）安裝上皆會執行。 |  |
| [Disable telemetry](#disable-telemetry) | 停止傳送使用事件、當機報告、裝置資訊與搜尋文字。下載、購買與 AI 功能照常運作。 |  |
| [Remove ads](#remove-ads) | 移除橫幅廣告與全螢幕廣告。廣告 SDK 不會啟動。 |  |
| [Unlock premium](#unlock-premium) | 解鎖進階功能，不需要應用程式內購買。 |  |

</details>

<details open>
<summary>📦 LINE&nbsp;&nbsp;•&nbsp;&nbsp;42 個修補</summary>
<br>

**🎯 支援版本:**

| 26.19.0 | 26.19.2 | 26.20.0 |
| :---: | :---: | :---: |

| 💊&nbsp;修補 | 📜&nbsp;說明 | ⚙️&nbsp;選項 |
|----------|----------------|-----------|
| [[Ad] Hide ad views](#ad-hide-ad-views) | 隱藏 LINE 的展示廣告：LINE Ads 橫幅、聊天列表中的 Smart Channel 橫幅，以及 Google AdManager 廣告。 |  |
| [[Ad] Remove banner ads](#ad-remove-banner-ads) | 阻止 LINE 載入 Smart Channel 橫幅廣告。 |  |
| [[Call] Auto-record calls](#call-auto-record-calls) | 1對1通話接通後立即開始錄音。請先在「設定」>「LINE Labs」開啟通話錄音。在某些地區，未經同意錄音是違法的。 |  |
| [[Call] Record calls without notifying](#call-record-calls-without-notifying) | 1對1通話中，對方不會看到錄音橫幅，也不會聽到語音提示。在某些地區，未經同意錄音是違法的。 |  |
| [[Call] Remove recording time limit](#call-remove-recording-time-limit) | 錄音直到通話結束。LINE 會在 60 分鐘後停止語音錄音，並在 20 或 50 分鐘後停止視訊錄音。 |  |
| [[Call] Save recordings to device](#call-save-recordings-to-device) | 將每段通話錄音儲存到手機的 Movies/LINE 資料夾，而不是分享到 Keep 記事本（Keep 不接受超過 1 GB 的檔案）。 |  |
| [[Chat] Hide AI Friends button](#chat-hide-ai-friends-button) | 移除聊天分頁頂部的 AI 好友按鈕，改為顯示相簿按鈕。 |  |
| [[Chat] Hide Events button](#chat-hide-events-button) | 移除聊天室選單中的「活動」項目。 |  |
| [[Chat] Hide LINE GIFT button](#chat-hide-line-gift-button) | 移除聊天室「+」附件選單中的 LINE GIFT 圖示。 |  |
| [[Chat] Hide Transfer button](#chat-hide-transfer-button) | 移除聊天室「+」附件選單中的轉帳（LINE Pay）圖示。 |  |
| [[Chat] Hide attach menu extra tools](#chat-hide-attach-menu-extra-tools) | 移除聊天室「+」選單中由伺服器提供的工具（投票、行程等）。內建圖示會保留。 |  |
| [[Chat] Hide calendar buttons](#chat-hide-calendar-buttons) | 移除所有 LINE 行事曆按鈕：聊天分頁、聊天室工具列與選單，以及主頁分頁。 |  |
| [[Chat] Hide community button](#chat-hide-community-button) | 移除聊天分頁頂部的社群（OpenChat）按鈕。 |  |
| [[Chat] Hide tips under messages](#chat-hide-tips-under-messages) | 隱藏部分訊息（例如收到的影片）下方的「CHECK」提示。 |  |
| [[Chat] Keep chats unread](#chat-keep-chats-unread) | 開啟聊天室時，LINE 不會將其標示為已讀，也不會傳送已讀回條。「標示為已讀」仍可使用。 |  |
| [[Chat] Keep unsent messages](#chat-keep-unsent-messages) | 保留他人在 1對1 與群組聊天中收回的訊息，並在時間旁顯示紅色「已收回」標籤。不含 OpenChat。 |  |
| [[Chat] Show recent messages in notifications](#chat-show-recent-messages-in-notifications) | 聊天室的通知會顯示最近 8 則訊息，群組中也會在群組頭貼下方顯示每則訊息的傳送者。LINE 原本只顯示最新一則。貼圖會顯示為圖片。通知上的按鈕會保留。通話與其他通知不變。 |  |
| [[Chat] Show who read messages](#chat-show-who-read-messages) | 在群組訊息的長按選單中新增「已讀者」，列出已讀該訊息的成員。 |  |
| [[Fix] Restore Google login via Morphe MicroG](#fix-restore-google-login-via-morphe-microg) | 在重新簽署的版本上，透過 Morphe MicroG 讓「使用 Google 繼續」可用。Root Mount 不需要此修補。 |  |
| [[Fix] Restore biometric login](#fix-restore-biometric-login) | 在重新簽署的版本上，可再次綁定生物辨識登入。Root Mount 安裝不需要此修補。 |  |
| [[Fix] Restore chat backup sign-in via Morphe MicroG](#fix-restore-chat-backup-sign-in-via-morphe-microg) | 在重新簽署的版本上，透過 Morphe MicroG 讓 Google 雲端硬碟聊天備份與還原可用。Root Mount 不需要此修補。 |  |
| [[Fix] Restore location maps via Morphe MicroG](#fix-restore-location-maps-via-morphe-microg) | 在重新簽署的版本上，以 OpenFreeMap 圖磚重新顯示地圖。需要 Morphe MicroG 7.0.0 或更新版本。Root Mount 不需要此修補。 |  |
| [[Fix] Restore push notifications](#fix-restore-push-notifications) | LINE 完全關閉時，在重新簽署的版本上推播通知會再次運作，LINE 也能重新取得 Firebase Remote Config。Root Mount 安裝不需要此修補。 |  |
| [[General] Andrew's Patch Setting](#general-andrew-s-patch-setting) | 在 LINE「設定」中、「個人檔案」下方新增「Andrew's Patch Setting」。你可以在此開關部分修補，無需重新修補，也能查看感謝名單與授權。 |  |
| [[General] Block analytics](#general-block-analytics) | 阻止 LINE 向分析服務傳送使用事件，例如你開啟的畫面與點擊的按鈕。當機報告不變。 |  |
| [[General] Custom font](#general-custom-font) | 在 LINE 的字型頁面新增按鈕，可使用裝置上的字型檔。此頁面之後不再從伺服器載入 LINE 的字型清單。 |  |
| [[General] Enable themes on sub devices](#general-enable-themes-on-sub-devices) | 讓子裝置（登入同一帳號的平板或第二支手機）可使用佈景主題，以及深色模式下的黑色主題。並隱藏該處的佈景主題商店按鈕，因為 LINE 不會在子裝置上開啟商店。 |  |
| [[General] Hide Agent i buttons](#general-hide-agent-i-buttons) | 移除主頁標題列、搜尋列、錢包分頁標題列與「設定」中的 Agent i，並永久隱藏聊天中的 Agent i（連同「+」選單中的「在聊天中顯示 Agent i」開關）。 |  |
| [[General] Hide LINE AI image editing](#general-hide-line-ai-image-editing) | 移除 LINE AI 圖片編輯按鈕：訊息長按選單中的「AI 編輯」、圖片訊息旁的按鈕，以及聊天、相簿、記事與大頭貼檢視器中的按鈕。一般相片編輯器會保留。 |  |
| [[General] Hide new item badges](#general-hide-new-item-badges) | 隱藏標示新項目的綠點與 N 標記，包括標題列按鈕、分頁、選單、清單與設定列。未讀訊息數不變。 |  |
| [[General] Open links in external browser](#general-open-links-in-external-browser) | 用預設瀏覽器開啟網頁連結，而不是 LINE 內建瀏覽器。LIFF 迷你應用程式與 LINE 連結仍在 LINE 內開啟。 |  |
| [[General] Redirect LINE Pay](#general-redirect-line-pay) | 以獨立的 LINE Pay 應用程式開啟 LINE Pay，因此在重新簽署版本上會失敗的完整性檢查不會執行。 |  |
| [[General] Trust user-installed CAs](#general-trust-user-installed-cas) | 讓 LINE 信任你安裝的憑證授權單位，使你自己的 HTTPS 代理伺服器可讀取 LIFF 與迷你應用程式的網頁流量。銀行與 LINE Pay 仍固定憑證。供除錯使用。預設關閉。 |  |
| [[Home] Hide Home content feed](#home-hide-home-content-feed) | 移除主頁分頁好友列表下方的內容動態：LINE NEWS、官方帳號貼文與排行榜。 |  |
| [[Home] Hide Home modules](#home-hide-home-modules) | 隱藏主頁分頁上的推薦內容、熱門話題與廣告模組。 |  |
| [[Premium] Disable LINE Premium](#premium-disable-line-premium) | 隱藏所有 LINE Premium 的推銷、徽章與頁面。它不會解鎖任何功能，因為 Premium 由伺服器控管。 |  |
| [[Premium] Hide premium unsend upsells](#premium-hide-premium-unsend-upsells) | 移除「停用 LINE Premium」所遺留的 Premium 收回訊息推銷。一般收回訊息仍可使用。 |  |
| [[Premium] Unlock app icons](#premium-unlock-app-icons) | 讓你使用所有應用程式圖示，包括 Premium 與舊的合作圖示。即使開啟「停用 LINE Premium」，「設定」中仍會保留應用程式圖示頁面。 |  |
| [[Tab] Hide LINE TODAY tab](#tab-hide-line-today-tab) | 移除底部列的 LINE TODAY（新聞）分頁。 |  |
| [[Tab] Hide OpenChat tab](#tab-hide-openchat-tab) | 移除底部列的社群分頁。 |  |
| [[Tab] Hide Shopping tab](#tab-hide-shopping-tab) | 移除底部列的購物分頁，包括台灣的逛逛。 |  |
| [[Tab] Hide Wallet tab](#tab-hide-wallet-tab) | 移除底部列的錢包（LINE Pay）分頁。 |  |

</details>

<!-- PATCHES_END -->

#### 如何使用這些修補程式

點這裡把這些修補程式加入 Morphe：https://morphe.software/add-source?github=andrewliang25/morphe-patches

或在 Morphe 中把這個儲存庫網址加為修補來源：https://github.com/andrewliang25/morphe-patches

#### 在應用程式內調整修補程式

套用「[General] Andrew's Patch Setting」修補程式後，大部分修補程式都可以直接開啟或關閉，不必重新修補。在 LINE 中，開啟**設定**，再點**個人檔案**下方的
**Andrew's Patch Setting**。

部分變更會在應用程式重新啟動後才生效，畫面上會出現重新啟動的按鈕。建置時沒有加入的修補程式不會出現開關。

## 🗄️ 已停止維護的修補程式

本組合已不再包含下列修補程式。如要修補它們支援過的應用程式版本，請使用最後一個包含它們的版本。

| 應用程式 | 最後版本 | 最後支援的應用程式版本 | 後繼專案 |
|---|---|---|---|
| Facebook | [v4.5.0](https://github.com/andrewliang25/morphe-patches/releases/tag/v4.5.0) | 577.0.0.50.72 | [SysAdminDoc/HushFacebook](https://github.com/SysAdminDoc/HushFacebook)：更新、新版 Facebook 的支援和新功能 |

## 🛠️ 建置

建置 Andrew's Patches 的方法，請參考
[Morphe 文件](https://github.com/MorpheApp/morphe-documentation)。

## ⚠️ 已知限制

### LINE：部分商店不接受 LINE Pay

**狀況：**在部分商店，LINE Pay 付款會開啟獨立的 **LINE Pay** 應用程式並顯示錯誤（[#161](https://github.com/andrewliang25/morphe-patches/issues/161)、[#220](https://github.com/andrewliang25/morphe-patches/issues/220)）。

**原因：**「[General] Redirect LINE Pay」會把付款改送到獨立的應用程式，因為修改過的 LINE 內建的 LINE Pay
無法通過完整性檢查。部分商店只接受從 LINE 內部發起的付款。修補程式不會修改付款程式碼，因為這可能導致帳號被停用。

**替代方法：**在這些商店改用其他方式付款。

### LINE：無法使用 Google 通行金鑰（重新簽署的版本）

**狀況：**在套用修補程式的（Standard）版本上，無法用通行金鑰登入，也無法建立通行金鑰
（[#256](https://github.com/andrewliang25/morphe-patches/issues/256)）。

**原因：**Google Play 服務只允許 LINE 原本的簽署使用通行金鑰。修補程式無法改變這一點，Morphe MicroG 也沒有幫助。

**替代方法：**改用 **Root Mount** 安裝，或用電話號碼和密碼、QR 碼登入。

### LINE：Google 登入、聊天備份和地圖需要官方的 Morphe MicroG

**狀況：**如果其他應用程式使用 Morphe MicroG 的套件名稱（8.0 以上是 `app.morphe.android.gms`，7.x 是 `app.revanced.android.gms`），例如舊的 ReVanced GmsCore，
「Restore Google login」、「Restore chat backup sign-in」和「Restore location maps」不會有作用。

**原因：**這些修補程式會把 Google 權杖送給 Morphe MicroG，地圖也會在 LINE 裡執行它的程式碼。所以只有簽署憑證和官方版本相同時才會使用它。

**替代方法：**從 Morphe MicroG（8.0 之前名為 MicroG-RE）的[官方版本](https://github.com/MorpheApp/morphe-microg/releases)安裝。安裝後請先開啟一次，再使用 LINE。
如果 LINE 顯示官方版本無法信任，請在 **Andrew's Patch Setting** 中關閉 **檢查 Morphe MicroG 憑證**。請只在已安裝官方版本時這樣做。

## 🙏 特別感謝

- [@f870103](https://github.com/f870103) — 借出 LINE 帳號供測試，並找到 LINE Pay 應用程式的轉址網址。
- [@uta-a](https://github.com/uta-a) — Google 登入修正、官方 Morphe MicroG 憑證檢查、「Hide Agent i buttons」中部分 Agent i 項目，以及「Show who read messages」的構想來自 [linimal](https://github.com/uta-a/linimal)。
- [@Sidepeekapp](https://github.com/Sidepeekapp) — 「Show recent messages in notifications」改寫自 [Sidepeek](https://github.com/Sidepeekapp/Sidepeek)（GPL-3.0）。

## ⭐ Star 歷史

<a href="https://www.star-history.com/?repos=andrewliang25%2Fmorphe-patches&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=andrewliang25/morphe-patches&type=date&theme=dark&legend=top-left&sealed_token=bcBbvce_G1Ww6apQwWC74HNf7mWANZkAaRZC-jk1TFjdlCjsmb6zKtbPBByRyJB45-ZldU6RwekQ_WAKV_L62P8tuslW7Q6a39UdAaFAxan0cj5UX8WxgG3DwF68QJZq5GmmKaDE-njntBl3WJLxf6_jMvUI7Tq2ap83khC5cDb_Y12NL8p271Sk3fSN" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=andrewliang25/morphe-patches&type=date&legend=top-left&sealed_token=bcBbvce_G1Ww6apQwWC74HNf7mWANZkAaRZC-jk1TFjdlCjsmb6zKtbPBByRyJB45-ZldU6RwekQ_WAKV_L62P8tuslW7Q6a39UdAaFAxan0cj5UX8WxgG3DwF68QJZq5GmmKaDE-njntBl3WJLxf6_jMvUI7Tq2ap83khC5cDb_Y12NL8p271Sk3fSN" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=andrewliang25/morphe-patches&type=date&legend=top-left&sealed_token=bcBbvce_G1Ww6apQwWC74HNf7mWANZkAaRZC-jk1TFjdlCjsmb6zKtbPBByRyJB45-ZldU6RwekQ_WAKV_L62P8tuslW7Q6a39UdAaFAxan0cj5UX8WxgG3DwF68QJZq5GmmKaDE-njntBl3WJLxf6_jMvUI7Tq2ap83khC5cDb_Y12NL8p271Sk3fSN" />
 </picture>
</a>

## 📜 授權條款

Andrew's Patches 採用 [GNU General Public License v3.0](LICENSE) 授權。
