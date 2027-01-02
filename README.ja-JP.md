# 🧩 Andrew's Patches

[English](README.md) | [繁體中文](README.zh-TW.md) | 日本語 | [ไทย](README.th-TH.md) | [Bahasa Indonesia](README.id-ID.md)

LINE 向けの Morphe パッチです。

## ❓ 概要

これは [LINE](https://line.me)（`jp.naver.line.android`）向けの
[Morphe](https://github.com/MorpheApp) パッチです。Morphe CLI または
Morphe Manager でパッチを適用すると、改変した APK をビルドできます。

> 💡 **自分でビルドしたくない場合は？**
> [andrewliang25/patched-apps](https://github.com/andrewliang25/patched-apps/releases) からパッチ適用済みのアプリをダウンロードできます。

> このプロジェクトは、Morphe オープンソースプロジェクト、LINE、LY Corporation、Facebook、Meta とは関係ありません。
> これらの団体はこのプロジェクトを推奨しておらず、作成にも関わっていません。

## 🩹 パッチ一覧

パッチの説明は自動で生成され、翻訳されます。パッチの名前は英語のままです。

<!-- PATCHES_START EXPANDED -->
> **[v5.1.1-dev.1](https://github.com/andrewliang25/morphe-patches/releases/tag/v5.1.1-dev.1)**&nbsp;&nbsp;•&nbsp;&nbsp;`dev`&nbsp;&nbsp;•&nbsp;&nbsp;合計 47 件のパッチ
<details open>
<summary>📦 ProCCD&nbsp;&nbsp;•&nbsp;&nbsp;5 件のパッチ</summary>
<br>

**🎯 対応バージョン:**

| 5.5.0 |
| :---: |

| 💊&nbsp;パッチ | 📜&nbsp;説明 | ⚙️&nbsp;オプション |
|----------|----------------|-----------|
| [Bypass signature check](#bypass-signature-check) | 再署名した(スタンドアロン)インストールで、起動時にアプリが終了しないようにします。元の署名を保つ Root Mount(モジュール)インストールではオフにしてください。 |  |
| [Bypass unofficial check](#bypass-unofficial-check) | アプリのコードが改変されたときに表示される「非公式バージョン」の警告を止めます。このチェックは、再署名したインストールと Root Mount（モジュール）インストールの両方で実行されます。 |  |
| [Disable telemetry](#disable-telemetry) | 利用イベント、クラッシュレポート、端末情報、検索テキストの送信を停止します。ダウンロード、購入、AI 機能はそのまま使えます。 |  |
| [Remove ads](#remove-ads) | バナー広告と全画面広告を削除します。広告 SDK は起動しません。 |  |
| [Unlock premium](#unlock-premium) | プレミアム機能のロックを解除します。アプリ内課金は不要です。 |  |

</details>

<details open>
<summary>📦 LINE&nbsp;&nbsp;•&nbsp;&nbsp;42 件のパッチ</summary>
<br>

**🎯 対応バージョン:**

| 26.19.0 | 26.19.2 | 26.20.0 |
| :---: | :---: | :---: |

| 💊&nbsp;パッチ | 📜&nbsp;説明 | ⚙️&nbsp;オプション |
|----------|----------------|-----------|
| [[Ad] Hide ad views](#ad-hide-ad-views) | LINE のディスプレイ広告を非表示にします。LINE Ads バナー、トーク一覧の Smart Channel バナー、Google AdManager 広告が対象です。 |  |
| [[Ad] Remove banner ads](#ad-remove-banner-ads) | LINE が Smart Channel のバナー広告を読み込まないようにします。 |  |
| [[Call] Auto-record calls](#call-auto-record-calls) | 1対1の通話がつながると同時に録音を開始します。先に「設定」>「LINE Labs」で通話録音をオンにしてください。同意のない録音は違法となる地域があります。 |  |
| [[Call] Record calls without notifying](#call-record-calls-without-notifying) | 1対1の通話で、相手に録音バナーは表示されず、アナウンスも聞こえません。同意のない録音は違法となる地域があります。 |  |
| [[Call] Remove recording time limit](#call-remove-recording-time-limit) | 通話が終わるまで録音します。LINE は音声録音を60分、ビデオ録音を20分または50分で止めます。 |  |
| [[Call] Save recordings to device](#call-save-recordings-to-device) | 通話の録音を、Keep メモに共有する代わりに、スマートフォンの Movies/LINE フォルダに保存します。Keep メモは1 GB を超えるファイルを受け付けません。 |  |
| [[Chat] Hide AI Friends button](#chat-hide-ai-friends-button) | トークタブのヘッダーから AI フレンドボタンを削除します。代わりにアルバムボタンが表示されます。 |  |
| [[Chat] Hide Events button](#chat-hide-events-button) | トークルームのメニューから「イベント」の行を削除します。 |  |
| [[Chat] Hide LINE GIFT button](#chat-hide-line-gift-button) | トークルームの「+」添付メニューから LINE GIFT のタイルを削除します。 |  |
| [[Chat] Hide Transfer button](#chat-hide-transfer-button) | トークルームの「+」添付メニューから送金（LINE Pay）のタイルを削除します。 |  |
| [[Chat] Hide attach menu extra tools](#chat-hide-attach-menu-extra-tools) | トークルームの「+」メニューから、サーバーが提供するツール（投票、スケジュールなど）を削除します。内蔵のタイルは残ります。 |  |
| [[Chat] Hide calendar buttons](#chat-hide-calendar-buttons) | すべての LINE カレンダーボタンを削除します。トークタブ、トークのツールバーとメニュー、ホームタブが対象です。 |  |
| [[Chat] Hide community button](#chat-hide-community-button) | トークタブのヘッダー上部からオープンチャットのボタンを削除します。 |  |
| [[Chat] Hide tips under messages](#chat-hide-tips-under-messages) | 受信した動画など、一部のメッセージの下に出る「CHECK」のヒントを非表示にします。 |  |
| [[Chat] Keep chats unread](#chat-keep-chats-unread) | トークを開いても、LINE は既読にせず、既読通知も送りません。「既読にする」は引き続き使えます。 |  |
| [[Chat] Keep unsent messages](#chat-keep-unsent-messages) | 1:1 とグループのトークで、相手が送信取消したメッセージを残し、時刻の横に赤い「送信取消」ラベルを表示します。オープンチャットは対象外です。 |  |
| [[Chat] Show recent messages in notifications](#chat-show-recent-messages-in-notifications) | トークの通知に最近の8件のメッセージを表示し、グループではグループの画像の下に各メッセージの送信者も表示します。LINE は最新の1件しか表示しません。スタンプは画像で表示します。通知のボタンはそのまま残ります。通話やその他の通知は変わりません。 |  |
| [[Chat] Show who read messages](#chat-show-who-read-messages) | グループのメッセージの長押しメニューに「既読」を追加します。メッセージを読んだメンバーを一覧で表示します。 |  |
| [[Fix] Restore Google login via Morphe MicroG](#fix-restore-google-login-via-morphe-microg) | 再署名したビルドで、Morphe MicroG を通して「Google で続行」を使えるようにします。Root Mount では不要です。 |  |
| [[Fix] Restore biometric login](#fix-restore-biometric-login) | 再署名したビルドで、生体認証ログインを再び連携できるようにします。Root Mount でのインストールにはこのパッチは不要です。 |  |
| [[Fix] Restore chat backup sign-in via Morphe MicroG](#fix-restore-chat-backup-sign-in-via-morphe-microg) | 再署名したビルドで、Morphe MicroG を通して Google ドライブのトークバックアップと復元を使えるようにします。Root Mount では不要です。 |  |
| [[Fix] Restore location maps via Morphe MicroG](#fix-restore-location-maps-via-morphe-microg) | 再署名したビルドで、OpenFreeMap のタイルを使って地図を再び表示します。Morphe MicroG 7.0.0 以降が必要です。Root Mount では不要です。 |  |
| [[Fix] Restore push notifications](#fix-restore-push-notifications) | LINE を完全に終了しているとき、再署名したビルドでプッシュ通知が再び動作します。LINE は Firebase Remote Config も再び取得できます。Root Mount でのインストールにはこのパッチは不要です。 |  |
| [[General] Andrew's Patch Setting](#general-andrew-s-patch-setting) | LINE の「設定」の「プロフィール」の下に「Andrew's Patch Setting」を追加します。ここで、パッチを再適用せずに一部のパッチをオン/オフでき、クレジットとライセンスも確認できます。 |  |
| [[General] Block analytics](#general-block-analytics) | LINE が分析サービスに利用イベント(開いた画面やタップしたボタンなど)を送るのを止めます。クラッシュレポートは変わりません。 |  |
| [[General] Custom font](#general-custom-font) | LINE のフォントページに、端末のフォントファイルを使うボタンを追加します。このページは LINE のフォント一覧をサーバーから読み込まなくなります。 |  |
| [[General] Enable themes on sub devices](#general-enable-themes-on-sub-devices) | サブ端末(同じアカウントでログインしたタブレットや2台目のスマートフォン)でテーマと、ダークモードのブラックテーマを使えるようにします。LINE はサブ端末でショップを開かないため、そこでは着せかえショップのボタンを非表示にします。 |  |
| [[General] Hide Agent i buttons](#general-hide-agent-i-buttons) | ホームのヘッダー、検索バー、ウォレットタブのヘッダー、設定から Agent i を削除し、トーク内の Agent i を常に非表示にします。「+」メニューの「トークで Agent i を表示」スイッチも含みます。 |  |
| [[General] Hide LINE AI image editing](#general-hide-line-ai-image-editing) | LINE の AI 画像編集ボタンを削除します。メッセージの長押しメニューの「AI 編集」、画像メッセージの横のボタン、トーク、アルバム、ノート、プロフィール写真のビューアのボタンが対象です。通常の写真エディタは残ります。 |  |
| [[General] Hide new item badges](#general-hide-new-item-badges) | 新しい項目を示す緑のドットと N バッジを、ヘッダーボタン、タブ、メニュー、リスト、設定行で非表示にします。未読メッセージ数は変わりません。 |  |
| [[General] Open links in external browser](#general-open-links-in-external-browser) | ウェブリンクを LINE のアプリ内ブラウザではなく、既定のブラウザで開きます。LIFF ミニアプリと LINE のリンクは LINE 内に残ります。 |  |
| [[General] Redirect LINE Pay](#general-redirect-line-pay) | LINE Pay を単独の LINE Pay アプリで開きます。そのため、再署名したビルドで失敗する整合性チェックは実行されません。 |  |
| [[General] Trust user-installed CAs](#general-trust-user-installed-cas) | 自分でインストールした認証局を LINE が信頼するようにし、自分の HTTPS プロキシで LIFF とミニアプリのウェブ通信を読めるようにします。銀行と LINE Pay は固定されたままです。デバッグ用です。初期設定はオフです。 |  |
| [[Home] Hide Home content feed](#home-hide-home-content-feed) | ホームタブの友だちリストの下にあるコンテンツフィードを削除します。LINE NEWS、公式アカウントの投稿、ランキングが対象です。 |  |
| [[Home] Hide Home modules](#home-hide-home-modules) | ホームタブのおすすめコンテンツ、話題のトピック、広告のモジュールを非表示にします。 |  |
| [[Premium] Disable LINE Premium](#premium-disable-line-premium) | LINE プレミアムの案内、バッジ、ページをすべて非表示にします。プレミアムはサーバーが制御するため、何もロック解除しません。 |  |
| [[Premium] Hide premium unsend upsells](#premium-hide-premium-unsend-upsells) | 「LINE プレミアムを無効にする」が残す、送信取消のプレミアム案内を削除します。通常の送信取消は引き続き使えます。 |  |
| [[Premium] Unlock app icons](#premium-unlock-app-icons) | プレミアムや過去のコラボアイコンを含む、すべてのアプリアイコンを使えるようにします。「LINE プレミアムを無効にする」がオンでも、アプリアイコンのページは設定に残ります。 |  |
| [[Tab] Hide LINE TODAY tab](#tab-hide-line-today-tab) | 下部バーから LINE TODAY(ニュース)タブを削除します。 |  |
| [[Tab] Hide OpenChat tab](#tab-hide-openchat-tab) | 下部バーからオープンチャットタブを削除します。 |  |
| [[Tab] Hide Shopping tab](#tab-hide-shopping-tab) | 下部バーからショッピングタブを削除します。台湾の逛逛(Discover)も含みます。 |  |
| [[Tab] Hide Wallet tab](#tab-hide-wallet-tab) | 下部バーからウォレット(LINE Pay)タブを削除します。 |  |

</details>

<!-- PATCHES_END -->

#### パッチの使い方

ここをクリックして、これらのパッチを Morphe に追加します：https://morphe.software/add-source?github=andrewliang25/morphe-patches

または、このリポジトリの URL を Morphe のパッチソースとして追加します：https://github.com/andrewliang25/morphe-patches

#### アプリ内でパッチを変更する

「[General] Andrew's Patch Setting」パッチを適用すると、もう一度パッチを適用しなくても、ほとんどのパッチを
オンまたはオフにできます。LINE では、**設定**を開き、**プロフィール**の下の **Andrew's Patch Setting** を
開きます。

一部の変更は、アプリの再起動後に反映されます。その場合、画面に再起動のボタンが表示されます。
ビルドに含めなかったパッチにはスイッチがありません。

## 🗄️ 終了したパッチ

以下のパッチはこのバンドルに含まれなくなりました。対応していたアプリのバージョンにパッチを適用するには、
それらを含む最後のリリースを使ってください。

| アプリ | 最後のリリース | 最後に対応したアプリのバージョン | 後継 |
|---|---|---|---|
| Facebook | [v4.5.0](https://github.com/andrewliang25/morphe-patches/releases/tag/v4.5.0) | 577.0.0.50.72 | [SysAdminDoc/HushFacebook](https://github.com/SysAdminDoc/HushFacebook)：更新、新しい Facebook バージョンへの対応、新機能 |

## 🛠️ ビルド

Andrew's Patches をビルドするには、
[Morphe のドキュメント](https://github.com/MorpheApp/morphe-documentation)の手順に従ってください。

## ⚠️ 既知の制限

### LINE：一部の店舗で LINE Pay が使えない

**内容：**一部の店舗では、LINE Pay の支払いで単体の **LINE Pay** アプリが開き、エラーが表示されます
（[#161](https://github.com/andrewliang25/morphe-patches/issues/161)、[#220](https://github.com/andrewliang25/morphe-patches/issues/220)）。

**原因：**「[General] Redirect LINE Pay」は支払いを単体のアプリに送ります。改変された LINE の中の LINE Pay は
整合性チェックで失敗するためです。一部の店舗は LINE 内からの支払いだけを受け付けます。アカウント停止の
おそれがあるため、パッチは支払いのコードを変更しません。

**回避策：**これらの店舗では、別の方法で支払ってください。

### LINE：Google のパスキーが使えない（再署名したビルド）

**内容：**パッチ適用済み（Standard）のビルドでは、パスキーでのログインも、パスキーの作成もできません
（[#256](https://github.com/andrewliang25/morphe-patches/issues/256)）。

**原因：**Google Play 開発者サービスは、LINE の元の署名にだけパスキーを許可します。パッチでは変更できず、
Morphe MicroG でも解決しません。

**回避策：**Root Mount でインストールするか、電話番号とパスワード、または QR コードでログインしてください。

### LINE：Google ログイン、トークのバックアップ、地図には公式の Morphe MicroG が必要

**内容：**別のアプリが Morphe MicroG のパッケージ名（8.0 以降は `app.morphe.android.gms`、7.x は `app.revanced.android.gms`）を使っている場合（例：古い ReVanced GmsCore）、
「Restore Google login」「Restore chat backup sign-in」「Restore location maps」は動作しません。

**原因：**これらのパッチは Google のトークンを Morphe MicroG に送り、地図では Morphe MicroG のコードを LINE の中で実行します。
そのため、署名証明書が公式リリースと同じ場合にだけ使います。

**回避策：**Morphe MicroG（8.0 より前の名前は MicroG-RE）を[公式リリース](https://github.com/MorpheApp/morphe-microg/releases)からインストールしてください。インストール後、LINE を使う前に一度開いてください。
公式リリースが信頼できないと LINE に表示される場合は、**Andrew's Patch Setting** の **Morphe MicroG の証明書を確認** をオフにしてください。公式リリースをインストールしているときだけ、
オフにしてください。

## 🙏 謝辞

- [@f870103](https://github.com/f870103) — テスト用の LINE アカウントを貸してくれ、LINE Pay アプリのリダイレクト URL を見つけてくれました。
- [@uta-a](https://github.com/uta-a) — Google ログインの修正、公式 Morphe MicroG の証明書チェック、「Hide Agent i buttons」の一部の Agent i 項目、および「Show who read messages」は [linimal](https://github.com/uta-a/linimal) のアイデアに基づいています。
- [@Sidepeekapp](https://github.com/Sidepeekapp) — 「Show recent messages in notifications」は [Sidepeek](https://github.com/Sidepeekapp/Sidepeek)（GPL-3.0）を基にしています。

## ⭐ スター履歴

<a href="https://www.star-history.com/?repos=andrewliang25%2Fmorphe-patches&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=andrewliang25/morphe-patches&type=date&theme=dark&legend=top-left&sealed_token=bcBbvce_G1Ww6apQwWC74HNf7mWANZkAaRZC-jk1TFjdlCjsmb6zKtbPBByRyJB45-ZldU6RwekQ_WAKV_L62P8tuslW7Q6a39UdAaFAxan0cj5UX8WxgG3DwF68QJZq5GmmKaDE-njntBl3WJLxf6_jMvUI7Tq2ap83khC5cDb_Y12NL8p271Sk3fSN" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=andrewliang25/morphe-patches&type=date&legend=top-left&sealed_token=bcBbvce_G1Ww6apQwWC74HNf7mWANZkAaRZC-jk1TFjdlCjsmb6zKtbPBByRyJB45-ZldU6RwekQ_WAKV_L62P8tuslW7Q6a39UdAaFAxan0cj5UX8WxgG3DwF68QJZq5GmmKaDE-njntBl3WJLxf6_jMvUI7Tq2ap83khC5cDb_Y12NL8p271Sk3fSN" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=andrewliang25/morphe-patches&type=date&legend=top-left&sealed_token=bcBbvce_G1Ww6apQwWC74HNf7mWANZkAaRZC-jk1TFjdlCjsmb6zKtbPBByRyJB45-ZldU6RwekQ_WAKV_L62P8tuslW7Q6a39UdAaFAxan0cj5UX8WxgG3DwF68QJZq5GmmKaDE-njntBl3WJLxf6_jMvUI7Tq2ap83khC5cDb_Y12NL8p271Sk3fSN" />
 </picture>
</a>

## 📜 ライセンス

Andrew's Patches は [GNU General Public License v3.0](LICENSE) でライセンスされています。
