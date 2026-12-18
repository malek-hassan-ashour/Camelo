# CAMELO Browser for Android

CAMELO is a minimalist, privacy-focused Android browser built with Kotlin, Jetpack Compose, and Android WebView. It is maintained by **Malek Hassan Ashour** and derived from the open-source DuckDuckGo Android browser (Apache License 2.0), preserving upstream notices and layering in independent open-source privacy, reading, security, and translation components.

---

## Current Version

| Field | Value |
|---|---|
| **Version Name** | `1.1.0` |
| **Version Code** | `3` |
| **Application ID** | `com.camelo.browser` |
| **Namespace** | `com.camelo.browser` |
| **Repository** | `https://github.com/malek-hassan-ashour/camelo` |

---

## Project Overview

CAMELO provides a clean, responsive browsing experience designed around explicit user control and transparent privacy protections. Version `1.1.0` introduces a refreshed visual design system (soft ice-blue light mode, deep obsidian/graphite dark mode, refined blue accents, a 3-column menu tile sheet, Tab Manager with active blue borders, and a visual theme picker with live mini previews), alongside previously integrated content-blocking, anti-fingerprinting, reading mode, encrypted password vault, RSS feed, picture-in-picture, and lightweight EN↔AR translation modules.

---

## Feature Status Summary

Only features present and verified in the current repository are listed below:

| Feature | Status | Implementation Summary |
|---|---|---|
| Core Android WebView browsing & tabs | Implemented | Multi-tab browsing, active/incognito tab switcher, desktop mode toggle, find in page, share page, downloads via system manager |
| Bookmarks, shortcuts & history | Implemented | Stored locally via Room (`CameloDatabase`) with favorites grid on the New Tab page |
| Fireproof sites & data clearing ("Fire") | Implemented | Clears tabs, history, and cookies while preserving explicitly Fireproofed domains |
| DuckDuckGo-derived tracker list & HTTPS upgrade | Implemented | Curated tracker database, HTTPS auto-upgrade, GPC header signaling, URL tracking-parameter stripping |
| Brave `adblock-rust` JNI layer | Implemented | `libcamelo_adblock.so` (`arm64-v8a`, `armeabi-v7a`, `x86_64`) + runtime HTTPS download of EasyList & EasyPrivacy |
| Anti-Fingerprinting Protection | Implemented | Separate license-segregated document-start JS assets (`ddg_core_protections.js` & strict-only `canvasblocker_strict_rects.js`) |
| Reader Mode | Implemented | `Readability4J 1.0.8` extraction + `Jsoup 1.21.1` XSS sanitization; adjustable font size |
| RSS News Feed & Editorial News Grid | Implemented | `prof18/RSS-Parser 6.0.10` + `Jsoup 1.21.1` HTML cleanup; 2-column Editorial News cards + local topic matching |
| Encrypted Password Vault & Autofill Status | Implemented | Local AES-256-GCM storage backed by Android Keystore (`android:allowBackup="false"`); links to system Autofill settings |
| Picture-in-Picture (PiP) | Implemented | Android system PiP API (16:9 aspect ratio) triggered from the browser menu |
| Lightweight Page Translation (EN ↔ AR) | Implemented | JS DOM injector (`camelo_translator.js`) + MyMemory Free API over HTTPS with explicit consent & in-memory cache |
| GitHub Release Update Checker | Implemented | Queries GitHub Releases API via WorkManager + optional `POST_NOTIFICATIONS` alert |
| Bilingual UI & RTL Support | Implemented | English (`values/`) and Arabic (`values-ar/`) with manual RTL/LTR override |
| Appearance & Theme Picker (`v1.1.0`) | Implemented | Light, Dark, and System Default visual preview cards with live theme switching |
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

No committed screenshot PNG files are stored in the repository yet. The `v1.1.0` interface consists of:

- **Home Screen:** Soft ice-blue canvas (Light Mode) / obsidian canvas (Dark Mode), centered CAMELO emblem and wordmark, pill search/address bar, 4-column rounded square shortcuts, 2-column Editorial News card grid, Privacy Overview, and Camelo Player card.
- **Browser Interface:** Rounded pill URL bar with lock/shield indicator and reload/clear button, plus a dedicated bottom browsing bar (`Back`, `Forward`, `Search`, square tab-count badge, `Menu`).
- **Tab Manager:** 2-column preview grid with active/incognito segmented control, crisp blue border on the active tab, and a centered circular `+` button.
- **Browser Menu Sheet:** Rounded bottom sheet with a quick navigation strip and a 3-column grid of rounded action tiles.
- **Settings & Appearance:** Grouped obsidian/graphite cards (Dark Mode) / crisp white cards (Light Mode) with blue pill switches and a dedicated Appearance screen featuring live mini previews for **Light**, **Dark**, and **System Default**.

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
| `android.permission.POST_NOTIFICATIONS` | Optional runtime permission (Android 13+) for new GitHub release alerts |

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
│   ├── data/                               # Downloads, Room DB, RSS news, DataStore prefs, GitHub updates
│   ├── privacy/
│   │   ├── brave/                          # Brave adblock-rust JNI engine, EasyList/EasyPrivacy manager
│   │   └── fingerprint/                    # Anti-fingerprinting config, allowlist & manager
│   ├── reader/                             # Readability4J + Jsoup sanitizer
│   ├── security/                           # Android Keystore AES-256-GCM crypto & vault
│   ├── translation/                        # Translation injector, cache, MyMemory client, observer, restorer
│   └── ui/
│       ├── browser/                        # BrowserScreen, NewTabPage, Omnibar, BrowserSheets, TranslationBar
│       ├── components/                     # Shared top bar & bottom navigation bars
│       ├── library/                        # Bookmarks, History & Downloads screens
│       ├── navigation/                     # Type-safe Navigation Compose routes
│       ├── reader/                         # ReaderModeScreen
│       ├── settings/                       # Settings, Appearance, Privacy Center, Vault, Brave & FP sections
│       ├── tabs/                           # TabSwitcherScreen (Tab Manager)
│       └── theme/                          # Color, Theme, Typography & shared switch styling
└── res/
    ├── font/                               # Bundled Plus Jakarta Sans, Inter & JetBrains Mono
    ├── values/                             # English strings
    └── values-ar/                          # Arabic strings
```

---

## Tests

The project includes 5 local JVM / Robolectric test suites under `app/src/test/java/com/camelo/browser/`:

- `CameloStartupRobolectricTest`
- `BraveAdblockIntegrationRobolectricTest`
- `FingerprintingProtectionRobolectricTest`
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

- WebView shares a single `CookieManager` across regular and incognito tabs.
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
