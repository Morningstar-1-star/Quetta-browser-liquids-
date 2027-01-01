# Quetta Liquid Patches

Custom patch bundle **compatible with Morphe** for **Quetta Browser `2.2.8`** (`net.quetta.browser.official`, `versionCode 1560327`, `arm64-v8a`).

> **Important:** Use the standalone `QuettaBrowser-2.2.8-156032-arm64-v8a.apk` (direct APK), **not** an incomplete Play Store base split (`Quetta.apk` v2.3.0).

## Features Included

1. **Liquid Glass UI & Studio** (`ui/LiquidGlassUiPatch.kt` + `extensions/extension/...`)
   - Safari-style floating search/address bar pill (`CloakToolbarPhone`) with pure Android Framework **AGSL `RuntimeShader`** (zero Compose bloat): squircle SDF, bevel Snell refraction, RGB chromatic dispersion, 12-tap golden-angle interior scatter, pointer-reactive two-lobe specular rim, Fresnel edge line, and fingertip illumination.
   - **Jello touch physics** (`LiquidJelloPhysics.java`): critically-damped spring squash/stretch + live light following.
   - **Hybrid live backdrop** (`LiquidGlassRenderer.java`): throttled 1/6-res `PixelCopy` captures Chromium's `SurfaceView` (`CompositorView`) cleanly without black glass, with automatic frosted-gradient fallbacks on Android 10–12 / Battery Saver / Tint-Only mode.
   - Matching glass menus, sheets, and Settings backdrop + **long-press the pill** (or tap **Liquid Studio** in Settings) to tune optics live.
2. **Lightweight & Debloat**
   - **Remove Show Reader feature** (`RemoveShowReaderPatch.kt`): disables `CustomizeMenuShowReaderSwitch`, `has_reader_mode`, and hides `cmShowReader` / `autoReaderContainer`.
   - **Remove About settings** (`RemoveAboutSettingsPatch.kt`): disables `AboutChromeSettings` and hides `about` / `aboutPageLayout`.
   - **Hide Quetta Email Mask & Cloud** (`HideEmailMaskAndCloudPatch.kt`): disables Email Mask popups/OTP autofill and hides Quetta Cloud / Sync & Account views (live-toggleable in Liquid Studio).
   - **Block Quetta bundled extensions** (`BlockBundledExtensionsPatch.kt`, optional): blocks `q30_from_quetta.crx` & `q30_from_translator.crx`.
3. **Trackers & Privacy** (Quetta `2.2.8` exact)
   - **Remove trackers and analytics** (reused from `Sevoni/quetta-official-patches`, GPL-3.0): Mixpanel, Firebase, Sentry, Crashlytics, Chromium UMA, FCM/GMS manifest components.
   - **Neutralize Quetta 2.2.8 native endpoints** (`NeutralizeVendorEndpointsPatch.kt`): memory-safe 1 MB chunked same-length `.invalid` replacement in `lib/*.so` for `online-sentry.quetta.work`, `bcp.quetta.net`, `test-*.quetta.net`, plus optional toggles for `f.quetta.net` and `qt.quetta.net`.
   - **Remove debug info**, **Remove default browser promo**, **Remove rate us popup**, **Remove splash logo**, **Accumulate double-tap seek**, **Disable player brightness/volume swipes**, **Clone app** (`net.quetta.browser.liquid`).
4. **Replace Ad Blocker with uBlock Origin** (`ReplaceAdBlockerWithUBlockPatch.kt`)
   - Disables Quetta's bundled `.crx` loader (`Ltv4;->run()`) and built-in ad-blocker switch (`Lhql;->onCheckedChanged()`).
   - Downloads & bundles official `gorhill/uBlock` **`v1.78.2`** (`uBlock0_1.78.2.chromium.crx`, ID `fkgkibajhfbepljeaefdnfnegdcjomkh`) at CI build time and triggers Quetta's native `CloakBridgeImpl.preInstallExtension` cleanly.
   - *Note:* If a future Chromium build disables MV2, install **uBlock Origin Lite** (MV3) manually from Chrome Web Store / `uBlockOrigin/uBOL-home`.
5. **Direct Telegram Channel Storage** (`TelegramUploader.java`)
   - Zero-dependency Telegram Bot API multipart uploader (`sendVideo` / `sendPhoto` / `sendDocument` / `sendMessage`).
   - Enter your own **Bot Token** and **Channel Chat ID** inside **Liquid Studio** (stored locally in app-private `SharedPreferences`, never logged or committed).
   - Subject to Telegram Bot API's **50 MB** direct upload limit (larger videos can be trimmed first!).
6. **WhatsApp-Style Video Trim Downloader** (`VideoTrimDialog.java` + `MediaActionInterceptor.java`)
   - Intercepts `CloakBridgeImpl.openMedia` for video/HLS streams (`.m3u8`, `.mp4`, `.mkv`, `.webm`, `.mov`, `.mpd`).
   - Dual-handle interactive slider + exact `HH:MM:SS` inputs + **First 10m / Last 20m / Full** presets.
   - Powered by Quetta's **own built-in `FFmpegBridge`** (`libquettaffmpeg.so`) with input-side `-ss`/`-to` and `-c copy`, so HLS and seekable HTTP MP4 fetch only the trimmed range without downloading the full movie.
   - Optional 1-tap upload of the trimmed clip to your Telegram channel!

## Signing & Using With Morphe Manager

1. Open the **Actions** tab on GitHub — every push compiles and verifies `patches-*.mpp` automatically and uploads it as an artifact.
2. Morphe Manager requires **signed** `.mpp` bundles to add a remote source. Generate your own key locally using Morphe's CLI/docs and add its contents as a GitHub Actions secret named **`MORPHE_SIGNING_KEY`**.
3. Once set, pushes to `main` publish a signed GitHub Release automatically.
4. Add `https://github.com/Morningstar-1-star/Quetta-browser-liquids-` in Morphe Manager and patch `QuettaBrowser-2.2.8-156032-arm64-v8a.apk` (keep **Clone app** enabled for safe side-by-side testing).

## Legal & License

Licensed under **GPL-3.0** (see [LICENSE](LICENSE) and [NOTICE](NOTICE)). Keep personal modifications private and respect Quetta Networks' Terms of Service.
