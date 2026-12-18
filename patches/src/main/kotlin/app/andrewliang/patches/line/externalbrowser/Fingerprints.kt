package app.andrewliang.patches.line.externalbrowser

import app.morphe.patcher.Fingerprint

/**
 * `com.linecorp.browser.OpenUriActivity$b` — the single Intent builder for opening a
 * URL. For http/https URLs it switches on the `OpenUriActivity$a` browser-mode parameter to
 * decide Custom Tab vs in-app WebView vs external. Overwriting that mode parameter with
 * `EXTERNAL_WITHOUT_CUSTOMTABS` routes every web-URL open into LINE's own native
 * external-browser path (which has its own ActivityNotFoundException fallback). Non-web
 * schemes skip the mode switch, so LIFF / line:// / tel: do not change.
 *
 * Non-obfuscated class + a distinctive signature (returns Intent, takes the OpenUriActivity$a
 * mode). It is the only method of the class that returns an Intent. R8 renames it (`a` in 26.19.x,
 * `b` in 26.20.0) and in 26.20.0 inlines the web check that it called, so only the signature is
 * pinned.
 */
internal object OpenUriIntentBuilderFingerprint : Fingerprint(
    definingClass = "Lcom/linecorp/browser/OpenUriActivity\$b;",
    returnType = "Landroid/content/Intent;",
    parameters = listOf(
        "Lcom/linecorp/browser/OpenUriActivity\$b;",
        "Landroid/content/Context;",
        "Landroid/net/Uri;",
        "Lcom/linecorp/browser/OpenUriActivity\$a;",
        "L",
        "Z",
        "Ljava/lang/String;",
        "I",
    ),
)
