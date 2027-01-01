# Patches

> Generated from `patches-list.json` — **v1.0.0** (`main`) · **16 patches** across **1 app** · back to [README](README.md)

---

## Quetta Browser (net.quetta.browser.official)

**Supported versions:** `2.2.8`

| Patch | Details |
|---|---|
| **Accumulate double-tap seek** | Repeated double-taps on the left/right side of the built-in video players accumulate like YouTube (10 s, 20 s, 30 s... shown in a translucent counter on the tapped side instead of the static '10' icon) and reset to 10 s after a 1 second pause or when the direction changes. |
| **Block Quetta bundled extensions** | Prevents Quetta's bundled q30_from_quetta.crx and q30_from_translator.crx from auto-installing on clean installs, cutting background scripts running on &lt;all_urls&gt;. |
| **Clone app** | Changes the application ID, custom permission names, provider authorities and task affinities so the patched Quetta can be installed alongside the original app. The clone gets its own fresh profile (bookmarks, logins and settings are not shared with the original installation).<br><sub>Options: Package name</sub> |
| **Disable player brightness/volume swipes** | Vertical swipes on the left/right side of both built-in video players no longer change screen brightness or media volume. Horizontal swipe seeking and double-tap seeking are kept. |
| **Hide Quetta Email Mask &amp; Cloud** | Disables Quetta Email Mask popups/OTP autofill and hides Quetta Cloud / Sync &amp; Account views in Settings (toggleable live in Liquid Studio). |
| **Liquid Glass UI &amp; Studio** | Adds a Safari-style floating Liquid Glass search/address bar pill (AGSL RuntimeShader squircle refraction, RGB chromatic dispersion, specular rim, jello touch physics, and hybrid PixelCopy live backdrop on Android 13+ with frosted fallbacks on Android 10–12), matching glass menus/sheets/settings, and the in-app Quetta Liquid Studio control panel (long-press the pill or tap Liquid Studio in Settings). |
| **Neutralize Quetta 2.2.8 native endpoints** | Performs same-length RFC 2606 .invalid replacement in lib/*.so for Quetta 2.2.8 telemetry and test hosts (including online-sentry.quetta.work and bcp.quetta.net) while leaving component/ad-block updates working by default.<br><sub>Options: Block favicon proxy (f.quetta.net), Block start-page suggestions (qt.quetta.net)</sub> |
| **Remove About settings** | Prevents AboutChromeSettings from populating and pairs with Liquid Glass UI to hide R.id.about and R.id.aboutPageLayout in Quetta Settings. |
| **Remove Show Reader feature** | Disables the Show Reader / reader-mode toggle and probe so pages and menus stay lighter. Paired with Liquid Glass UI, reader menu items (cmShowReader, autoReaderContainer) are hidden automatically. |
| **Remove debug info** | Disables remote page debugging (DevTools server and DevTools screen), the hidden developer preference screen and removes the 'Debug web pages' permission. |
| **Remove default browser promo from menu** | Removes the default-browser promo from the 3-dot menu: the 'Set Quetta As Default Browser' banner in Quetta's bottom-sheet menu and the 'Make Quetta default' row in the Chromium-style app menu. The 'Set Quetta As Default Browser' item in Settings is kept. |
| **Remove rate us popup** | Disables the automatic 'Enjoy Quetta?' 5-star rating popup that appears on the start page. The manual 'Rate Us' item in settings keeps working. |
| **Remove splash logo** | Replaces the Quetta logo shown by the Android 12+ splash screen on launch with a fully transparent image. |
| **Remove trackers and analytics** | Disables Quetta analytics (Mixpanel / Firebase), crash reporting (Sentry / Crashlytics) and Java-side Chromium metrics, sets the Firebase collection opt-out flags and removes the Firebase Messaging / GMS measurement manifest components. |
| **Replace ad blocker with uBlock Origin** | Disables Quetta's bundled extensions and built-in ad-blocker switch, bundles the official gorhill/uBlock v1.78.2 CRX (downloaded &amp; SHA-256 verified during CI build), and queues it for installation via Quetta's native extension loader on launch. Can also be re-triggered from Liquid Studio. |
| **Video trim downloader &amp; Telegram storage** | Intercepts media streams (m3u8/mp4/mkv/webm) to offer a WhatsApp-style Trim &amp; Download studio powered by Quetta's built-in FFmpegBridge (-ss/-to stream copy without downloading the full movie) and direct Telegram Channel uploads via your own Bot Token &amp; Chat ID configured in Liquid Studio. |

---
