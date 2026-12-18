<div align="center">
  <img src="app/src/main/res/drawable-nodpi/img_camelo_launcher.png" alt="CAMELO Browser logo" width="112" height="112" style="border-radius: 24px;" />
  <h1>CAMELO Browser</h1>
  <p><strong>A privacy-focused, minimalist web browser for Android</strong></p>
  <p>Kotlin · Jetpack Compose · Material 3 · Room · DataStore</p>
  <p>
    <img src="https://img.shields.io/badge/version-1.0.0-0F152D?style=for-the-badge" alt="Version 1.0.0" />
    <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--36)-1B70E5?style=for-the-badge" alt="Android 8.0+ (API 26-36)" />
    <img src="https://img.shields.io/badge/Kotlin-2.2.21-7F52FF?style=for-the-badge" alt="Kotlin 2.2.21" />
    <img src="https://img.shields.io/badge/License-Apache%202.0-2EA44F?style=for-the-badge" alt="Apache License 2.0" />
  </p>
</div>

---

## CAMELO Browser Overview

CAMELO is an Android browser built on the platform `WebView` with a Jetpack Compose interface. It wraps browsing in a set of privacy controls that are implemented in the app's own code: a domain-based tracker blocker that inspects subresource requests, an HTTP-to-HTTPS upgrade step, removal of common tracking parameters from URLs, a Global Privacy Control signal injected into pages, per-site protection toggles, and an incognito tab mode that avoids persisting history and storage.

The app is a single Gradle module (`:app`) written in Kotlin, package and application ID `com.camelo.browser`. The interface is bilingual (English and Arabic) with an in-app layout-direction override, and the theme is a fixed Material 3 light/dark design with soft vertical gradients.

This document describes what the current source code in this repository actually does. Features that exist in code but have not been verified at runtime are marked as such.

---

## Key Features

Status values: **IMPLEMENTED** (present in code and wired to the UI), **PARTIALLY IMPLEMENTED** (present but limited or incomplete), **UNVERIFIED** (code exists, behaviour not tested against real sites), **NOT IMPLEMENTED**.

| Feature | Status | Where it lives |
| :--- | :--- | :--- |
| Smart address-bar routing (domains, IP/localhost, `camelo://` routes, search queries with URL encoding) | IMPLEMENTED | `privacy/UrlClassifier.kt` |
| Five switchable search engines (Google default, Startpage, Bing, Ecosia, Brave Search) | IMPLEMENTED | `data/preferences/PrivacyPreferencesRepository.kt` |
| Omnibar suggestions from bookmarks and history | IMPLEMENTED | `ui/browser/BrowserViewModel.kt`, `ui/browser/OmnibarAndChrome.kt` |
| Omnibar placement (top or bottom) | IMPLEMENTED | `ui/browser/OmnibarAndChrome.kt` |
| Find in page with match counter and next/previous | IMPLEMENTED | `ui/browser/OmnibarAndChrome.kt`, `ui/browser/WebViewController.kt` |
| Desktop / mobile user-agent switching | IMPLEMENTED | `ui/browser/WebViewController.kt` |
| System share sheet | IMPLEMENTED | `ui/browser/BrowserScreen.kt` |
| Domain-based tracker blocking with per-site and global counters in Room | IMPLEMENTED | `ui/browser/WebViewController.kt`, `privacy/TrackerDatabase.kt`, `data/local/` |
| HTTP to HTTPS upgrade with IP/localhost exception and an upgrade counter | IMPLEMENTED | `privacy/UrlClassifier.kt`, `ui/browser/BrowserViewModel.kt` |
| Tracking-parameter stripping (`utm_*`, `fbclid`, `gclid`, `dclid`, `gbraid`, `wbraid`, `igshid`, `msclkid`, `mc_*`) | IMPLEMENTED | `privacy/UrlClassifier.kt` |
| Global Privacy Control (`navigator.globalPrivacyControl`) injection | IMPLEMENTED | `ui/browser/WebViewController.kt` |
| Per-site protection whitelist and privacy dashboard | IMPLEMENTED | `ui/settings/PrivacyCenterScreen.kt`, `data/local/` |
| Bounded ad-click attribution exemptions | IMPLEMENTED | `privacy/AdClickAttributionManager.kt` |
| YouTube ad endpoint interception and DOM cleanup scripts | PARTIALLY IMPLEMENTED | `privacy/TrackerDatabase.kt`, `privacy/YouTubeAdAndSegmentScripts.kt` |
| Camelo Player (`camelo://player/`, `youtube-nocookie.com` embed, Always / Ask / Never, optional new tab) | IMPLEMENTED | `privacy/UrlClassifier.kt`, `ui/browser/BrowserViewModel.kt` |
| Sponsor-segment skip via the `CameloBridge` JavaScript bridge | PARTIALLY IMPLEMENTED | `ui/browser/WebViewController.kt`, `ui/settings/SettingsScreens.kt` |
| Standard and incognito tabs with a visual switcher | IMPLEMENTED | `ui/tabs/TabSwitcherScreen.kt`, `ui/browser/WebViewController.kt` |
| Clear/wipe browsing data while keeping fireproof sites signed in | IMPLEMENTED | `ui/browser/WebViewController.kt`, `data/local/` |
| Bookmarks, favourites, home shortcuts, bookmark search | IMPLEMENTED | `ui/library/BookmarksAndHistoryScreens.kt`, `ui/browser/NewTabPage.kt` |
| User-created bookmark folders | NOT IMPLEMENTED | Bookmarks are grouped by fixed "Favourites" and "All saved" views only |
| History with search and per-entry deletion | IMPLEMENTED | `ui/library/BookmarksAndHistoryScreens.kt`, `data/local/CameloDao.kt` |
| Downloads through Android `DownloadManager` with type filters, retry/remove and `FileProvider` open/share | IMPLEMENTED | `data/downloads/DownloadController.kt`, `ui/library/DownloadsScreen.kt` |
| Fixed light/dark gradient theme | IMPLEMENTED | `ui/theme/Color.kt`, `ui/theme/Theme.kt` |
| English and Arabic strings with an LTR/RTL/Auto override | IMPLEMENTED | `app/src/main/res/values/`, `app/src/main/res/values-ar/`, `MainActivity.kt` |
| Font scaling (85%, 100%, 115%, 130%) | IMPLEMENTED | `ui/settings/SettingsScreens.kt`, `ui/theme/Theme.kt` |
| News feed (DEV Community, Spaceflight News, Wikipedia featured content) | UNVERIFIED | `data/news/NewsRepository.kt` |
| GitHub release update check with a periodic worker and notification | UNVERIFIED | `data/updates/GitHubReleaseManager.kt`, `data/updates/ReleaseCheckWorker.kt` |
| Automated unit/UI tests | PARTIALLY IMPLEMENTED | One Robolectric test exists in `app/src/test/`; the CI workflow builds the APK but does not run tests |

---

## Privacy and Security

What the code does:

- **Tracker blocking** is applied in `WebViewClient.shouldInterceptRequest`, matching request hosts against a hard-coded domain list in `privacy/TrackerDatabase.kt`. Each domain maps to a company and a category (for example Advertising, Analytics, Social Tracking). Blocks are logged per page and counted globally in Room. This is a curated list, not a complete blocklist service.
- **HTTPS upgrade** rewrites `http://` navigations to `https://` in `UrlClassifier.resolve`, except for IP addresses and `localhost`. Each upgrade increments a counter shown in the Privacy Center.
- **Tracking parameters** are removed from outgoing URLs before navigation when the setting is on (default on).
- **Global Privacy Control** is injected as `navigator.globalPrivacyControl = true` into loaded pages when enabled. Sites are not obliged to honour it.
- **Third-party cookies** are disabled for the app's `WebView` via `CookieManager.setAcceptThirdPartyCookies(webView, false)`.
- **Incognito tabs** set `domStorageEnabled = false`, `databaseEnabled = false`, `cacheMode = LOAD_NO_CACHE` and `setAcceptCookie(false)`, do not write history entries, and clear history, cache and form data when the tab is destroyed.
- **Backup** is disabled with `android:allowBackup="false"`, so local browsing data is not included in Android cloud backup.
- **History** entries are skipped for `about:`, `camelo://` and `duck://` URLs, and are never written from incognito tabs.

Limits worth knowing:

- `android:usesCleartextTraffic="true"` is set in the manifest. Traffic can still be plain HTTP when a site does not support HTTPS or when the upgrade is disabled.
- `setAcceptCookie(false)` used for incognito tabs acts on the global `CookieManager`, so cookie acceptance is switched off application-wide while that call is in effect, not only for the incognito tab.
- Tracker blocking and YouTube ad handling depend on fixed pattern lists in the source. They are not a guarantee, and site changes can break them without notice.
- No security claim in this project has been independently audited.

---

## Browser Capabilities

| Capability | Behaviour |
| :--- | :--- |
| Engine | Android `WebView` with `androidx.webkit` |
| Tabs | Multiple tabs, separate standard and incognito groups, grid switcher with previews |
| Navigation | Back/forward, reload, stop, home, `camelo://` internal routes |
| Search | Five engines, switchable in Settings; Google is the default |
| Downloads | Android `DownloadManager`, progress polling, type filters (All Files, PDFs, Images, APKs, Videos) |
| Media | Camelo Player route for YouTube videos using `youtube-nocookie.com`; optional Sponsor-segment skip |
| Localisation | English and Arabic, with system, forced-LTR or forced-RTL layout direction |
| Appearance | Material 3 light and dark schemes with fixed gradients; four font-size steps |
| Data | Room database (version 3) for bookmarks, history, fireproof sites, whitelist, tracker logs and downloads; DataStore for settings |

---

## Technology Stack

| Layer | Technology | Version |
| :--- | :--- | :--- |
| Language | Kotlin | 2.2.21 (JVM target 21) |
| UI | Jetpack Compose + Material 3 | Compose BOM 2025.05.00 |
| Navigation | Navigation Compose | 2.9.0 |
| Serialization | kotlinx-serialization-json | 1.8.1 |
| Architecture | `AndroidViewModel` + `StateFlow` | Lifecycle 2.9.0 |
| Local database | Room (KSP) | 2.7.1, database version 3 |
| Annotation processing | KSP | 2.3.6 |
| Preferences | DataStore Preferences | 1.1.7 |
| Web engine | Android WebView + androidx.webkit | webkit 1.13.0 |
| Background work | WorkManager | 2.10.1 |
| Concurrency | Kotlin Coroutines | 1.10.2 |
| Images | Coil Compose | 2.7.0 |
| Build | Android Gradle Plugin / Gradle wrapper | AGP 9.1.1 / Gradle 9.3.1 |
| Tests | JUnit 4 + Robolectric | 4.13.2 / 4.16.1 |

All versions are read from `gradle/libs.versions.toml` and `gradle/wrapper/gradle-wrapper.properties`.

---

## Architecture Overview

The app is a single module with a thin layered split:

- **Presentation** — Compose screens under `ui/` (`browser`, `library`, `settings`, `tabs`, `theme`, `navigation`), driven by `BrowserViewModel` exposing `StateFlow` state.
- **Domain helpers** — `privacy/` contains URL classification and parameter stripping, the tracker domain table, the ad-click exemption manager, and the injected JavaScript for YouTube handling.
- **Data** — `data/local/` holds the Room database, DAO, entities and repository; `data/preferences/` wraps DataStore settings; `data/downloads/` wraps `DownloadManager`; `data/news/` fetches remote feeds; `data/updates/` checks GitHub releases.
- **Wiring** — `CameloApplication` builds an `AppContainer` holding the database, repositories and managers, which the ViewModel reads.
- **WebView lifecycle** — `WebViewController` creates, configures and destroys one `WebView` per tab, and owns the JavaScript bridge, tracker interception and download listener.

There is no dependency-injection framework and no multi-module split.

---

## Supported Android Versions

| Setting | Value |
| :--- | :--- |
| `minSdk` | 26 (Android 8.0) |
| `targetSdk` | 36 |
| `compileSdk` | 36 |
| Java / Kotlin JVM target | 21 |
| Build toolchain | Gradle 9.3.1, AGP 9.1.1, JDK 21 |

The notification permission is requested only on Android 13 and later; on older versions release notifications use the legacy channel behaviour.

---

## Installation

There is no published release or store listing for this project yet, so installation means building and installing the APK yourself:

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The CI workflow described below also uploads the debug APK as a build artifact.

---

## Build Instructions

Requirements:

| Requirement | Version |
| :--- | :--- |
| JDK | 21 |
| Android SDK platform | 36 |
| Android SDK build-tools | 36.0.0 |
| Gradle | supplied by the wrapper (9.3.1) |

Commands:

```bash
# Debug build - needs no signing setup
./gradlew assembleDebug

# Android Lint
./gradlew lint

# Unit tests (the Robolectric test in app/src/test)
./gradlew testDebugUnitTest

# Release build - requires signing configuration, see below
./gradlew assembleRelease
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Release signing is not stored in the repository. `app/build.gradle.kts` reads the keystore from environment variables or from a `keystore.properties` file at the repository root, which is gitignored:

| Key in `keystore.properties` | Environment variable |
| :--- | :--- |
| `storeFile` | `CAMELO_KEYSTORE_PATH` |
| `storePassword` | `CAMELO_KEYSTORE_PASSWORD` |
| `keyAlias` | `CAMELO_KEY_ALIAS` |
| `keyPassword` | `CAMELO_KEY_PASSWORD` |

If a release task is requested without those values, the build stops with a message naming the missing keys. Debug builds use the Android Gradle plugin's own debug keystore and need no setup.

Continuous integration lives in `.github/workflows/android-debug.yml`. On every push to `main` and on manual dispatch it sets up JDK 21 and the Android SDK, builds the debug APK, uploads it as the `camelo-debug-apk` artifact, and additionally builds and uploads a signed release APK when the four repository secrets `CAMELO_KEYSTORE_BASE64`, `CAMELO_KEYSTORE_PASSWORD`, `CAMELO_KEY_ALIAS` and `CAMELO_KEY_PASSWORD` are present.

---

## Project Structure

```text
.
├── .github/workflows/android-debug.yml    # CI: debug APK, optional signed release APK
├── app/
│   ├── build.gradle.kts                   # App module: SDK levels, signing, dependencies
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/camelo/browser/
│       │   │   ├── CameloApplication.kt   # AppContainer wiring
│       │   │   ├── MainActivity.kt        # Nav host, locale and RTL overrides
│       │   │   ├── data/                  # downloads, local (Room), news, preferences, updates
│       │   │   ├── privacy/               # URL classifier, tracker table, ad scripts
│       │   │   └── ui/                    # browser, components, library, navigation, settings, tabs, theme
│       │   └── res/                       # drawables, fonts, mipmaps, values, values-ar, xml
│       └── test/java/com/camelo/browser/  # Robolectric test
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/libs.versions.toml
├── gradle/wrapper/
├── metadata.json                          # Export metadata (not used by the Android build)
├── public/assets/aistudio/                # Design documents kept with the project
├── LICENSE
├── NOTICE
└── THIRD_PARTY_NOTICES.md
```

---

## Permissions

| Permission | Why |
| :--- | :--- |
| `android.permission.INTERNET` | Loading pages and fetching remote feeds and release metadata |
| `android.permission.ACCESS_NETWORK_STATE` | Connectivity checks for background work and downloads |
| `android.permission.POST_NOTIFICATIONS` | Release-available notifications on Android 13 and later |

The app declares no storage permissions; downloads go through the system `DownloadManager`, and files are shared with a `FileProvider` (`${applicationId}.fileprovider`).

---

## Open Source Licenses

The repository's `LICENSE` file contains the Apache License 2.0 text and carries a DuckDuckGo copyright header. `NOTICE` and `THIRD_PARTY_NOTICES.md` are the DuckDuckGo Android project's notice files, kept unmodified. They are the authoritative licence texts for this repository; see [LICENSE](LICENSE), [NOTICE](NOTICE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

---

## Third-Party Attributions

- **DuckDuckGo Android** — `NOTICE` and `THIRD_PARTY_NOTICES.md` come from that project, and `metadata.json` describes CAMELO as based on DuckDuckGo Android. Those notices also cover DuckDuckGo's `translate-kit` (Apache-2.0) and the Duck Sans typeface restriction.
- **Google AI Studio** — `metadata.json` and the `public/assets/aistudio/` documents are export artifacts of the design work, not part of the Android build.
- **Libraries** — the AndroidX, Kotlin, KotlinX, Coil, Room, WorkManager and Robolectric components listed in the Technology Stack table are used under their own licences (mostly Apache-2.0).
- **Remote content** — the news feature reads from the DEV Community API, the Spaceflight News API and Wikipedia's public REST feed; each service's own terms apply.

Fonts bundled with the app are Inter, JetBrains Mono and Plus Jakarta Sans (`app/src/main/res/font/`).

---

## Copyright and Ownership

The Android application in this repository is developed by **Malek Hassan Ashour**. The `LICENSE`, `NOTICE` and `THIRD_PARTY_NOTICES.md` files retain their original upstream copyright notices and must not be read as transferring that upstream work to the app's author.

---

## Known Limitations

- **No published release.** `versionName` is `1.0.0` and `versionCode` is `1`, but the repository has no tags and no GitHub releases, so the in-app update check has nothing to find yet.
- **The licensing files and the source do not match.** `NOTICE`, `THIRD_PARTY_NOTICES.md` and the header of `LICENSE` describe DuckDuckGo components, but the repository contains no DuckDuckGo source files: the app is a self-contained single-module Compose/WebView project. This needs a decision from the project owner.
- **Ad blocking is best-effort.** YouTube ad handling and tracker blocking rely on fixed patterns in the source and are not verified against current site behaviour.
- **Tests are minimal.** One Robolectric test exists; there is no instrumentation test suite and CI does not run tests.
- **Cleartext traffic is allowed** (`usesCleartextTraffic="true"`), and incognito cookie handling toggles the global cookie manager.
- **News and update-check features are unverified at runtime.** Their network endpoints and notification behaviour have not been exercised in this repository.
