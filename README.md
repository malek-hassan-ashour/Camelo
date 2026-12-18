<div align="center">
  <img src="app/src/main/res/drawable/img_camelo_launcher.png" alt="CAMELO Browser Logo" width="112" height="112" style="border-radius: 24px;" />
  <h1>CAMELO Browser</h1>
  <p><strong>Privacy-First, Minimalist Mobile Web Browser for Android</strong></p>
  <p>
    Built with Kotlin, Jetpack Compose, Material Design 3, Room Persistence, and DataStore.<br/>
    Designed and engineered by <strong>Malek Hassan Ashour</strong>.
  </p>

  <p>
    <img src="https://img.shields.io/badge/Version-v1.0.0-0F152D?style=for-the-badge" alt="Version v1.0.0" />
    <img src="https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026--36)-1B70E5?style=for-the-badge" alt="Android API 26-36" />
    <img src="https://img.shields.io/badge/Kotlin-2.2.21-7F52FF?style=for-the-badge" alt="Kotlin 2.2.21" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.05-4285F4?style=for-the-badge" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/License-Apache%202.0-2EA44F?style=for-the-badge" alt="Apache 2.0 License" />
  </p>
</div>

---

## Executive Overview

**CAMELO** (`com.camelo.browser`) is a minimalist, high-trust Android web browser engineered to combine distraction-free ergonomics with always-on network and script-level privacy enforcement. Every core browser experience—from multi-tab incognito isolation and native system downloads to real-time tracker interception and bilingual RTL/LTR theming—is implemented natively using modern Android Jetpack architecture.

---

## Key Capabilities

### 1. Browsing & Omnibar Engine
- **Smart Intent Routing**: Automatically distinguishes direct domains, IP/localhost addresses, `camelo://` internal routes, and search queries with automatic URL-encoding.
- **Configurable Search Providers**: Defaults to **Google**, with instant switching between **Startpage**, **Bing**, **Ecosia**, and **Brave Search**.
- **Adaptive Omnibar & Suggestions**: Supports Top and Bottom omnibar placement, live autocomplete across saved bookmarks and browsing history, Find in Page with match counters, Desktop/Mobile user-agent switching, and system share sheet integration.

### 2. Multi-Layer Privacy & Protection Center
- **Request-Level Tracker Blocking**: Inspects subresource network requests in `WebViewClient.shouldInterceptRequest` against categorized tracker domains (Advertising, Analytics, Social, Attribution) and logs blocked companies per page and globally in Room.
- **Automatic HTTPS Upgrade**: Transparently upgrades `http://` navigation to encrypted `https://` while preserving local development hosts (`localhost`, `127.0.0.1`) and tracking encrypted upgrade metrics.
- **Tracking Parameter Stripping**: Sanitizes outbound URLs by removing telemetry query keys such as `utm_*`, `fbclid`, `gclid`, `dclid`, `gbraid`, `wbraid`, `igshid`, `msclkid`, and `mc_*`.
- **Global Privacy Control (GPC)**: Injects `navigator.globalPrivacyControl = true` across loaded pages when enabled.
- **Per-Site Whitelisting & Privacy Dashboard**: Tap the omnibar lock/shield badge at any time to inspect connection encryption, blocked networks on the active site, or toggle protection for a specific domain.
- **Privacy-Preserving Ad Click Attribution**: Supports bounded, temporary tab/domain exemptions when explicitly clicking search ads without cross-site profiling.

### 3. Media Experience — Camelo Player & Ad Shield
- **YouTube Ad Blocking**: Intercepts YouTube ad endpoints and injects DOM cleanup scripts, with both persistent preferences and session-scoped *"Disable Until Relaunch"* controls.
- **Camelo Player (`camelo://player/`)**: Distraction-free embedded video playback (`youtube-nocookie.com`) without algorithmic feed clutter, configurable as **Always**, **Ask Every Time**, or **Never**, with optional new-tab launch.
- **Sponsor Segment Skip**: Monitors video progress via `CameloBridge` to offer **Ask to Skip** or **Always Skip** with an instant **Undo Skip** control.

### 4. Tab Isolation, Fireproof Sites & Library
- **Active & Incognito Tab Manager**: Dedicated visual grid switcher separating standard tabs from Incognito tabs (no history logging, `LOAD_NO_CACHE`, disabled DOM/cookie persistence, automatic cache wipe on close).
- **One-Tap Clear / Fire Action**: Clear the active tab or wipe all tabs, history, storage, and cookies—while selectively preserving signed-in sessions for user-designated **Fireproof Sites**.
- **Bookmarks, Home Shortcuts & History**: Persistent Room-backed library with starred home shortcuts, folder/search filtering, and full history management.
- **System Download Manager**: Real integration with Android `DownloadManager`, live transfer progress polling, MIME-type filtering (`All Files`, `PDFs`, `Images`, `APKs`, `Videos`), retry/remove controls, and `FileProvider` open/share actions.

### 5. Adaptive Design System & Localization
- **Day & Night Atmospheric Gradients**:
  - **Light Mode (Daytime)**: Airy sky-blue wash (`#DCE8FF` → `#EDF3FF` → `#F9F9FB`) paired with crisp white cards and high-contrast ink typography.
  - **Dark Mode (Nighttime)**: Deep midnight-navy gradient (`#101C36` → `#0B1120` → `#090A0D`) calibrated for comfortable low-light reading.
- **Bilingual LTR / RTL Support**: Full localization in **English** and **Arabic (`العربية`)**, plus an in-app RTL/LTR layout direction toggle and configurable WebView/UI font scaling (`85%` – `130%`).

---

## Technology Stack

| Layer | Technology / Library | Version / Spec |
| :--- | :--- | :--- |
| **Language** | Kotlin | `2.2.21` (JVM 21) |
| **UI Framework** | Jetpack Compose + Material 3 | Compose BOM `2025.05.00` |
| **Navigation** | Navigation Compose (Type-Safe Routes) | `2.9.0` + `kotlinx-serialization` `1.8.1` |
| **Architecture** | MVVM (`AndroidViewModel` + `StateFlow`) | Lifecycle `2.9.0` |
| **Local Database** | Room (with KSP Annotation Processing) | Room `2.7.1` / KSP `2.3.6` |
| **Preferences** | Jetpack DataStore Preferences | `1.1.7` |
| **Web Engine** | Android WebView + `androidx.webkit` | `1.13.0` |
| **Concurrency** | Kotlin Coroutines & Flow | `1.10.2` |
| **Build System** | Android Gradle Plugin (AGP) | `9.1.1` (`minSdk 26`, `targetSdk 36`) |

---

## Project Architecture

```text
app/src/main/java/com/camelo/browser/
├── CameloApplication.kt                  # Application container & repository wiring
├── MainActivity.kt                       # Edge-to-edge host, NavHost, locale & RTL overrides
├── data/
│   ├── downloads/DownloadController.kt   # Android DownloadManager integration & FileProvider actions
│   ├── local/
│   │   ├── CameloDatabase.kt             # Room database (v3)
│   │   ├── CameloDao.kt                  # Bookmarks, history, fireproof, whitelist, logs, downloads
│   │   ├── CameloRepository.kt           # Unified local data repository & shortcut seeding
│   │   └── Entities.kt                   # Room entity definitions
│   └── preferences/
│       └── PrivacyPreferencesRepository.kt # DataStore settings (search, theme, privacy, player, RTL)
├── privacy/
│   ├── AdClickAttributionManager.kt      # Bounded ad-click attribution manager
│   ├── TrackerDatabase.kt                # Tracker domain & YouTube ad request matching
│   ├── UrlClassifier.kt                  # Smart URL/search resolution, parameter stripping, player URIs
│   └── YouTubeAdAndSegmentScripts.kt     # YouTube ad CSS/DOM filter & segment progress bridge
└── ui/
    ├── browser/                          # BrowserScreen, ViewModel, NewTabPage, Omnibar, Sheets, WebView
    ├── components/CameloChrome.kt        # Brand top bar, 5-tab bottom navigation, protection badge
    ├── library/                          # Bookmarks, History, and Downloads screens
    ├── navigation/CameloRoutes.kt        # @Serializable navigation destinations
    ├── settings/                         # Privacy Center, Settings, Ad Blocking, Camelo Player, Fireproof
    ├── tabs/TabSwitcherScreen.kt         # Active & Incognito tab manager
    └── theme/                            # Material 3 Light/Dark schemes, typography, day/night gradients
```

---

## Getting Started

### Prerequisites
- **JDK 21** (required by Gradle & Kotlin toolchain)
- **Android SDK** with Build Tools & Platform **API 36** (`minSdk 26`)

### Build Commands

```bash
# Build Debug APK
./gradlew assembleDebug

# Build Release APK
./gradlew assembleRelease

# Run Android Lint checks
./gradlew lint
```

The compiled debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## Privacy & Security Invariants
- `android:allowBackup="false"` prevents unintended cloud backup of local browsing artifacts.
- Third-party cookies are disabled globally in WebView (`setAcceptThirdPartyCookies(..., false)`).
- Incognito tabs suppress history persistence, disable DOM/database storage, force `LOAD_NO_CACHE`, and clear cookies/cache on disposal.
- Internal protocols (`about:`, `camelo://`) are excluded from browsing history logs.

---

## License & Open-Source Attribution

This project is distributed under the **Apache License, Version 2.0**. See [`LICENSE`](LICENSE) for the full license text.

**CAMELO v1.0.0** is developed by **Malek Hassan Ashour** and contains architecture and privacy components derived from open-source **Apache-2.0** software (see [`NOTICE`](NOTICE) and [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) for preserved copyright and third-party notices).
