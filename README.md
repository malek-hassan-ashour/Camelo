# CAMELO Browser for Android: Privacy-Focused, with Adblock, Arabic RTL and a Data Usage Meter

[![Latest release](https://img.shields.io/github/v/release/malek-hassan-ashour/Camelo?label=release&color=1F6FEB)](https://github.com/malek-hassan-ashour/Camelo/releases/latest)
[![Release downloads](https://img.shields.io/github/downloads/malek-hassan-ashour/Camelo/total?label=downloads&color=2EA043)](https://github.com/malek-hassan-ashour/Camelo/releases)
[![License](https://img.shields.io/github/license/malek-hassan-ashour/Camelo?label=license)](https://github.com/malek-hassan-ashour/Camelo/blob/main/LICENSE)
[![Minimum Android](https://img.shields.io/badge/min%20Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://github.com/malek-hassan-ashour/Camelo#supported-android-versions)

CAMELO is a lightweight, privacy-focused Android browser built on a single Android WebView with Kotlin and Jetpack Compose. It combines request-level adblock and tracker protection with a full Arabic RTL browser interface (English included), an on-device Data Usage Meter, incognito tabs that close themselves when you leave the app, reader mode, an encrypted local password vault, RSS news and lightweight EN↔AR page translation. It is maintained by **Malek Hassan Ashour** and derived from the open-source DuckDuckGo Android browser (Apache License 2.0), preserving upstream notices and layering in independent open-source privacy, reading, security, and translation components.

---

## Download

[![Download the latest APK](https://img.shields.io/badge/Download_latest_APK-2EA043?style=for-the-badge&logo=android&logoColor=white)](https://github.com/malek-hassan-ashour/Camelo/releases/latest/download/app-release.apk)

The button always points at the newest release, so nothing here needs editing after a new version ships. The same download, the feature list and the screenshots are also on the landing page: **https://malek-hassan-ashour.github.io/Camelo/** Every release is signed with the same key, so the APK installs as an update over an older version without uninstalling it or losing data.

---

## Current Version

| Field | Value |
|---|---|
| **Version Name** | `1.2.1` |
| **Version Code** | `5` |
| **Application ID** | `com.camelo.browser` |
| **Namespace** | `com.camelo.browser` |
| **Repository** | `https://github.com/malek-hassan-ashour/Camelo` |

---

## Screenshots

The interface ships in Arabic with full RTL support, and these are the app's own screens as they appear on a phone.

| | |
|---|---|
| <img src="docs/screenshots/home-light.jpg" alt="CAMELO Android browser Home screen in light theme: omnibox, shortcut tiles, Smart Mode toggle and RSS news feed" width="260"> | <img src="docs/screenshots/home-dark.jpg" alt="CAMELO Android browser Home screen in dark theme: omnibox, shortcut tiles, Smart Mode toggle and RSS news feed" width="260"> |
| **Home, light theme.** Omnibox, shortcut tiles, Smart Mode and the news feed. | **Home, dark theme.** The same layout on the deep navy background. |
| <img src="docs/screenshots/menu.jpg" alt="CAMELO Android browser menu bottom sheet with a quick navigation strip and tiles for bookmarks, history, downloads, privacy and data usage" width="260"> | <img src="docs/screenshots/downloads.jpg" alt="CAMELO Android browser downloads screen with PDF, APK, images and video filter chips" width="260"> |
| **Browser menu.** Quick navigation strip and tiles for bookmarks, history, downloads, privacy, data usage, gallery and clearing data. | **Downloads.** Filter chips for PDF, APK, images and video. |
| <img src="docs/screenshots/incognito.jpg" alt="CAMELO Android browser incognito tab page in Arabic explaining what is and is not saved" width="260"> | |
| **Incognito.** Explains what is not saved and closes its tabs when you leave the app. | |

---

## Project Overview

CAMELO provides a clean, responsive browsing experience designed around explicit user control and transparent privacy protections. Version `1.2.1` builds on the soft blue glassmorphism light mode and deep obsidian dark mode with a redesigned Arabic-first (RTL) Home screen, a gently animated Home background with battery/thermal safeguards, an on-device **Data Usage Meter** with locale-aware units (EN/AR), a **Gallery** powered by `Media3`, automatic Incognito session closing on app exit, and previously integrated content-blocking, anti-fingerprinting, reading mode, encrypted password vault, RSS feed, picture-in-picture, and lightweight EN↔AR translation modules.

## نظرة عامة بالعربية

**CAMELO (كاميلو)** متصفح أندرويد خفيف يهتم بالخصوصية، مبني على `Android WebView` بلغة Kotlin وواجهة Jetpack Compose. يجمع بين حجب الإعلانات والتتبّع على مستوى طلبات الشبكة، وواجهة عربية كاملة من اليمين إلى اليسار (RTL) مع إنجليزية كاملة، وعدّاد لاستهلاك الإنترنت داخل التطبيق، وتبويبات تصفح متخفٍّ تُغلق نفسها عند الخروج، ووضع قراءة، وخزنة كلمات مرور مشفّرة محلياً، وموجز أخبار RSS، وترجمة صفحات إنجليزي↔عربي خفيفة.

المتصفح مجاني ومفتوح المصدر بترخيص Apache 2.0، ومبني على شفرة متصفح DuckDuckGo لأندرويد مع الحفاظ على حقوق النسخ الأصلية. النسخة الحالية `1.2.1` وأقل إصدار مدعوم هو Android 8.0 (API 26).

- **تحميل آخر إصدار:** [app-release.apk](https://github.com/malek-hassan-ashour/Camelo/releases/latest/download/app-release.apk)
- **حجب الإعلانات:** على مستوى طلبات الشبكة فقط، بدون إخفاء عناصر CSS أو سكربتات.
- **الترجمة:** تعمل عبر خدمة MyMemory المجانية على الإنترنت، فلا تُستخدم مع الصفحات الخاصة أو الحساسة.

---

## Feature Status Summary

Only features present and verified in the current repository are listed below:

| Feature | Status | Implementation Summary |
|---|---|---|
| Core Android WebView browsing & tabs | Implemented | Multi-tab browsing, active/incognito tab switcher, persistent top Omnibox while browsing, desktop mode toggle, find in page, share page, downloads via system manager |
| Incognito mode & auto-close | Implemented | Dedicated Incognito landing view; leaving the app closes all Incognito tabs automatically (excluding configuration changes and PiP) |
| Bookmarks, shortcuts & history | Implemented | Stored locally via Room (`CameloDatabase` v5); 4-column Home shortcuts with cached favicons, "Add site", and long-press edit/remove/reorder |
| Fireproof sites & data clearing ("Fire") | Implemented | Clears tabs, history, and cookies while preserving explicitly Fireproofed domains |
| DuckDuckGo-derived tracker list & HTTPS upgrade | Implemented | Curated tracker database, HTTPS auto-upgrade, GPC header signaling, URL tracking-parameter stripping |
| Brave `adblock-rust` JNI layer | Implemented | `libcamelo_adblock.so` (`arm64-v8a`, `armeabi-v7a`, `x86_64`) + runtime HTTPS download of EasyList & EasyPrivacy |
| Anti-Fingerprinting Protection | Implemented | Separate license-segregated document-start JS assets (`ddg_core_protections.js` & strict-only `canvasblocker_strict_rects.js`) |
| Reader Mode | Implemented | `Readability4J 1.0.8` extraction + `Jsoup 1.21.1` XSS sanitization; adjustable font size |
| RSS News Feed & Editorial News Grid | Implemented | `prof18/RSS-Parser 6.0.10` + `Jsoup 1.21.1` HTML cleanup; cached, collapsible Chrome Discover-style feed with hero and compact cards plus matching skeleton loading cards |
| Data Usage Meter (`استهلاك الإنترنت`) | Implemented | Foreground `TrafficStats` deltas, Wi-Fi/mobile & browsing/downloads splits, approximate per-site ranking (Incognito excluded), billing cycle periods, RTL/LTR bar chart + table, live KB/s pill, 80%/100% alerts, CSV export, reset, Room v5 tables |
| Locale-aware data & speed units | Implemented | `DataUsageFormatter` and `DataUsageNotifier` automatically switch between English (`B`, `KB`, `MB`, `GB`, `KB/s`) and Arabic (`بايت`, `كيلوبايت`, `ميجابايت`, `جيجابايت`, `كيلوبايت/ث`) when app language changes, while honoring Eastern/Western digits |
| Local Gallery & Media Playback | Implemented | Local downloaded media library with `AndroidX Media3 1.7.1`, private storage management, and filename parsing |
| Encrypted Password Vault & Autofill Status | Implemented | Local AES-256-GCM storage backed by Android Keystore (`android:allowBackup="false"`); links to system Autofill settings |
| Picture-in-Picture (PiP) | Implemented | Android system PiP API (16:9 aspect ratio) triggered from the browser menu |
| Lightweight Page Translation (EN ↔ AR) | Implemented | JS DOM injector (`camelo_translator.js`) + MyMemory Free API over HTTPS with explicit consent & in-memory cache |
| GitHub Release Update Checker | Implemented | Queries GitHub Releases API via WorkManager + optional `POST_NOTIFICATIONS` alert |
| Bilingual UI, RTL & Digits | Implemented | English (`values/`) and Arabic (`values-ar/`) with manual RTL/LTR override, `IBM Plex Sans Arabic`, and Eastern/Western numeral toggle |
| Appearance & Animated Home Background | Implemented | Light, Dark, and System Default theme picker plus a calm 5-blob animated Home gradient (~30 fps, AGSL on API 33+, 0.5× Canvas fallback) with Battery Saver / `< 20%` battery / thermal / reduce-motion / low-RAM freeze toggles |
| Offline Neural Page Translation (e.g., Argos / Bergamot) | Planned / Not Bundled | Online mode only (`0 MB` download); native offline runtime is not bundled |
| Full System AutofillService Provider | Not Implemented | App provides a local encrypted vault and links to Android's system Autofill settings |
| Cosmetic / Scriptlet Ad-Blocking Rules | Not Implemented | Brave `adblock-rust` layer operates on network request matching only |

---

## Privacy & Security

- **Tracker & Content Blocking:** Requests are evaluated against a curated local tracker list and, when enabled, the Brave `adblock-rust` engine.
- **Anti-Fingerprinting:**
  - `app/src/main/assets/antifingerprint/ddg_core_protections.js` (Apache-2.0, adapted from `duckduckgo/content-scope-scripts` `released/26.3.0`) covers canvas, audio, hardware properties, screen size, battery, temporary storage, and strict-mode WebGL `readPixels` perturbation.
  - `app/src/main/assets/antifingerprint/canvasblocker_strict_rects.js` (MPL-2.0, adapted from `kkapsner/CanvasBlocker`) runs only in **Strict** mode on non-allowlisted sites for `DOMRect` and `TextMetrics`.
  - **Honest Limits:** WebView-level JavaScript injection cannot block OS/GPU-level entropy, network-layer TLS/HTTP2 fingerprinting, or WebRTC ICE leaks on every Android WebView build.
- **Local Password Vault:** Credentials are encrypted with AES-256-GCM using keys stored in the Android Keystore. Device backup is disabled (`android:allowBackup="false"`).
- **Important Security Caveats:**
  - `android:usesCleartextTraffic="true"` is currently set in `AndroidManifest.xml` so legacy `http://` pages can load when HTTPS upgrade is unavailable or disabled.
  - Android WebView shares a global `CookieManager` instance across tabs; **Incognito tabs** avoid writing history locally, but do not provide full process-level cookie isolation from regular tabs.

---

## Ad Blocking

CAMELO uses two separate, non-double-counted content-blocking layers:

1. **Built-in Tracker Protection & YouTube Ad/Segment Controls:** Curated tracker blocking plus YouTube-specific ad/sponsor script helpers and Camelo Player mode.
2. **Brave `adblock-rust` `0.13.7` (MPL-2.0):** Integrated via a minimal Rust JNI bridge (`libcamelo_adblock.so`). When enabled, CAMELO downloads **EasyList** (`https://easylist.to/easylist/easylist.txt`) and **EasyPrivacy** (`https://easylist.to/easylist/easyprivacy.txt`) directly over HTTPS at runtime rather than bundling third-party list files inside the APK. Network request matching is active; cosmetic element hiding and arbitrary scriptlet injection are not enabled.

---

## Reading Mode

Reader Mode extracts article prose from the active webpage using **`Readability4J 1.0.8`** (with its transitive `jsoup 1.11.2` excluded in favor of **`jsoup 1.21.1`**). Extracted HTML is sanitized via `Jsoup` to strip scripts, inline event handlers, and unsafe URL schemes before rendering in Compose with adjustable text sizing.

---

## Page Translation

Page translation is implemented with a lightweight JavaScript DOM extractor/restorer (`app/src/main/assets/translation/camelo_translator.js`) and zero extra native binaries or Gradle dependencies:

- Supports bidirectional **English ↔ Arabic** translation.
- Skips password inputs, form fields, code blocks, and URLs.
- Displays an explicit consent notice before transmitting extracted text over HTTPS to the **MyMemory Free API** (no API key, ~5,000 characters/day public quota).
- **Privacy Notice:** Do not translate private or sensitive pages; text sent to MyMemory may enter its public translation memory. Users can clear the in-memory cache or revoke consent at any time in Settings.

---

## Screenshots & Visual Design

The five screenshots above are committed in `docs/screenshots/`. The `v1.2.1` interface consists of:

- **Home Screen:** Animated soft blue radial-blob gradient in Light Mode (`#B8D2FF` base with `#CFE0FF`, `#9FC1FF`, `#E4EEFF`, `#A5D8FF`, `#C4C8FF`) / deep navy in Dark Mode (`#060A14` base with `#0B1B3A`, `#14306B`, `#1F4A9E`), single centered CAMELO emblem and wordmark, expandable central Omnibox (no misleading lock icon on Home), 4-column favicon shortcuts grid with "Add site" and long-press actions, clear Smart Mode toggle, collapsible cached news section with skeleton cards, and a subtle readability scrim preserving WCAG AA contrast.
- **Browser Interface:** Persistent pinned top Omnibox while browsing (secure lock / insecure warning indicator for real sites), rounded floating glassmorphic bottom browsing bar, and an optional live data usage pill.
- **Data Usage Screen:** Period filter chips (`Today`, `Last 7 days`, `This month`, `Custom cycle`), Wi-Fi vs mobile and browsing vs downloads split cards, RTL/LTR daily bar chart with accessible text-table toggle, top 10 approximate sites card, monthly mobile limit alerts, CSV export, and reset controls. All data and speed units follow the active app language (English `B/KB/MB/GB/KB/s` or Arabic `بايت/كيلوبايت/ميجابايت/جيجابايت/كيلوبايت/ث`).
- **Tab Manager:** 2-column preview grid with active/incognito segmented control, crisp blue border on the active tab, and a centered circular `+` button.
- **Browser Menu Sheet:** Rounded bottom sheet with a quick navigation strip and a 3-column grid of rounded action tiles.
- **Settings & Appearance:** Grouped obsidian/graphite cards (Dark Mode) / crisp white cards (Light Mode) with live theme preview cards, numeral style toggle (Eastern/Western digits), **Animated background**, and **Pause motion on power save** switches (both enabled by default).

---

## Technology Stack

Exact versions verified from `gradle/libs.versions.toml`:

| Component | Version |
|---|---|
| Android Gradle Plugin (AGP) | `9.1.1` |
| Kotlin | `2.2.21` |
| KSP | `2.3.6` |
| Jetpack Compose BOM | `2025.05.00` |
| Navigation Compose | `2.9.0` |
| Lifecycle Runtime / ViewModel Compose | `2.9.0` |
| Activity Compose | `1.10.1` |
| Kotlinx Serialization JSON | `1.8.1` |
| Kotlinx Coroutines Android | `1.10.2` |
| Room (Runtime / KTX / Compiler) | `2.7.1` |
| DataStore Preferences | `1.1.7` |
| AndroidX WebKit | `1.13.0` |
| WorkManager (`work-runtime-ktx`) | `2.10.1` |
| Coil Compose | `2.7.0` |
| Core KTX | `1.16.0` |
| Readability4J | `1.0.8` |
| Jsoup | `1.21.1` |
| prof18 RSS-Parser | `6.0.10` |
| AndroidX Media3 (`exoplayer`, `ui`, `common`) | `1.7.1` |
| Brave `adblock-rust` (native `.so`) | `0.13.7` (JNI `0.21.1`) |
| JUnit / Robolectric / Test Core | `4.13.2` / `4.16.1` / `1.6.1` |

---

## Supported Android Versions

| Setting | Value |
|---|---|
| `minSdk` | `26` (Android 8.0 Oreo) |
| `targetSdk` | `36` |
| `compileSdk` | `36` |
| Native ABIs (`libcamelo_adblock.so`) | `arm64-v8a`, `armeabi-v7a`, `x86_64` |

---

## Build Instructions

Debug builds require no release keystore or API keys:

```bash
# Run local JVM / Robolectric unit tests
./gradlew :app:testDebugUnitTest --console=plain

# Build the Debug APK
./gradlew :app:assembleDebug --console=plain
```

Output APK location:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Release builds require signing credentials (`CAMELO_KEYSTORE_PATH`, `CAMELO_KEYSTORE_PASSWORD`, `CAMELO_KEY_ALIAS`, `CAMELO_KEY_PASSWORD`) configured via environment variables or properties as documented in `app/build.gradle.kts`.

---

## Permissions (`AndroidManifest.xml`)

CAMELO declares only three permissions:

| Permission | Purpose |
|---|---|
| `android.permission.INTERNET` | Loading web pages, RSS feeds, filter lists, update checks, and opted-in translation requests |
| `android.permission.ACCESS_NETWORK_STATE` | Checking network availability before sync/download tasks |
| `android.permission.POST_NOTIFICATIONS` | Optional runtime permission (Android 13+) for new GitHub release and mobile data limit (80%/100%) alerts |

---

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml
├── assets/
│   ├── antifingerprint/
│   │   ├── canvasblocker_strict_rects.js   # MPL-2.0 (Strict mode only)
│   │   └── ddg_core_protections.js         # Apache-2.0
│   └── translation/
│       └── camelo_translator.js            # Lightweight DOM extractor/restorer
├── jniLibs/
│   ├── arm64-v8a/libcamelo_adblock.so
│   ├── armeabi-v7a/libcamelo_adblock.so
│   └── x86_64/libcamelo_adblock.so
├── java/com/camelo/browser/
│   ├── CameloApplication.kt
│   ├── MainActivity.kt
│   ├── data/                               # Downloads, Room DB (v5), RSS news, DataStore prefs, GitHub updates
│   ├── datausage/                          # TrafficStats sampler, Room entities/DAO, repository, formatter, notifier
│   ├── gallery/                            # Local media storage manager, filename parser, Room entities/DAO & VM
│   ├── privacy/
│   │   ├── brave/                          # Brave adblock-rust JNI engine, EasyList/EasyPrivacy manager
│   │   └── fingerprint/                    # Anti-fingerprinting config, allowlist & manager
│   ├── reader/                             # Readability4J + Jsoup sanitizer
│   ├── security/                           # Android Keystore AES-256-GCM crypto & vault
│   ├── translation/                        # Translation injector, cache, MyMemory client, observer, restorer
│   └── ui/
│       ├── browser/                        # BrowserScreen, NewTabPage, Omnibar, BrowserSheets, TranslationBar
│       ├── components/                     # Shared top bar, bottom navigation bars & cached favicons
│       ├── datausage/                      # Data Usage screen, bar chart, split cards, top sites, live pill & sheets
│       ├── gallery/                        # Gallery screens & Media3 playback UI
│       ├── library/                        # Bookmarks, History & Downloads screens
│       ├── navigation/                     # Type-safe Navigation Compose routes
│       ├── reader/                         # ReaderModeScreen
│       ├── settings/                       # Settings, Appearance, Privacy Center, Vault, Brave & FP sections
│       ├── tabs/                           # TabSwitcherScreen (Tab Manager)
│       └── theme/                          # Color, Theme, Typography, AnimatedBackgroundState & AnimatedGradientBackground
└── res/
    ├── font/                               # Bundled IBM Plex Sans Arabic, Plus Jakarta Sans, Inter & JetBrains Mono
    ├── values/                             # English strings
    └── values-ar/                          # Arabic strings
```

---

## Tests

The project includes 10 local JVM / Robolectric test files (12 test classes) under `app/src/test/java/com/camelo/browser/`:

- `AnimatedBackgroundUnitTest`
- `BraveAdblockIntegrationRobolectricTest`
- `CameloGalleryRobolectricTest` (includes `CameloGalleryUiSmokeRobolectricTest`)
- `CameloStartupRobolectricTest`
- `DataUsageMeterRobolectricTest` (includes `DataUsageUiSmokeRobolectricTest`)
- `FingerprintingProtectionRobolectricTest`
- `HomeRedesignUnitTest`
- `IncognitoModeRobolectricTest`
- `OpenSourceFeaturesRobolectricTest`
- `PageTranslationRobolectricTest`

Physical-device rendering, WebView JavaScript injection against live third-party sites, PiP transitions, and real-device RTL verification require manual testing on Android hardware.

---

## License & Developer Attribution

- **Developer:** Malek Hassan Ashour
- **Upstream Base:** Derived from DuckDuckGo Android under the **Apache License 2.0**. Original copyright notices are preserved in `LICENSE`, `NOTICE`, and `THIRD_PARTY_NOTICES.md`.
- **Component Licenses:**
  - `brave/adblock-rust` `0.13.7` & JNI bridge — **MPL-2.0**
  - `kkapsner/CanvasBlocker` excerpt (`canvasblocker_strict_rects.js`) — **MPL-2.0**
  - `duckduckgo/content-scope-scripts` excerpt (`ddg_core_protections.js`) — **Apache-2.0**
  - `dankito/Readability4J` `1.0.8` — **Apache-2.0**
  - `prof18/RSS-Parser` `6.0.10` — **Apache-2.0**
  - `jhy/jsoup` `1.21.1` — **MIT**

"DuckDuckGo" and "Brave" are trademarks of their respective owners and are referenced solely to document open-source provenance. CAMELO is an independent project and is not affiliated with or endorsed by either organization.

---

## Known Limitations

- **Data Usage Meter:** Measures app-level `TrafficStats` deltas while CAMELO is in the foreground (with a pause/resume capture), so totals may differ slightly from Android system usage. Per-site attribution is **approximate** (assigned to the active foreground tab at sample time).
- **Animated Home Background:** On Android 13+ (API 33+), the AGSL `RuntimeShader` runs directly on the GPU at full viewport resolution, while older Android versions and frozen frames use a `0.5×` reduced-resolution Canvas bitmap buffer. The ~30 fps cadence uses a `34 ms` coroutine delay rather than VSync alignment, thermal throttling detection requires Android 10 (API 29+), `ANIMATOR_DURATION_SCALE` is re-checked on resume, and bright overlap contrast is mitigated by a subtle static scrim.
- WebView shares a single `CookieManager` across regular and incognito tabs (though Incognito tabs auto-close when leaving the app and never record history or per-site data usage).
- `android:usesCleartextTraffic="true"` remains enabled for non-HTTPS fallback compatibility.
- Anti-fingerprinting via WebView JS cannot eliminate lower-layer network or GPU/OS fingerprints.
- Brave `adblock-rust` performs network request filtering only (no cosmetic CSS hiding or scriptlets).
- Page translation relies on the public MyMemory Free API (online only, rate-limited, unsuitable for private/confidential content).
- System-level Android `AutofillService` registration is not implemented; the vault is strictly local to CAMELO.
- GitHub Releases on `malek-hassan-ashour/camelo` are not published automatically by builds (currently no public release tag was returned during audit).

---

## Planned Features

- Bundled or downloadable offline neural translation runtime (e.g., Argos / Bergamot) for private, offline EN↔AR translation.
- Cosmetic CSS filtering support alongside `adblock-rust` network blocking.
- Dedicated isolated profile/cookie handling for incognito browsing when supported by WebView APIs.
- Expanded automated screenshot and RTL layout verification tests.
