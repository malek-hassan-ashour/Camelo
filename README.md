# Camelo

A privacy-first Android browser built with Kotlin, Jetpack Compose, Material Design 3, Room, and DataStore.

## Core Features

- **Private Search & Browsing**: Smart URL/search routing to DuckDuckGo, live history/bookmark autocomplete, Find in Page, Desktop Site mode, and share support.
- **Tracker & Privacy Protection**: Blocks known advertising, analytics, social, and attribution trackers (`WebViewClient.shouldInterceptRequest`), strips tracking URL parameters (`utm_*`, `fbclid`, `gclid`), enforces HTTPS upgrades, and injects Global Privacy Control (`navigator.globalPrivacyControl`).
- **Privacy-Preserving Ad Click Attribution**: Temporary per-tab/per-domain attribution exemptions with bounded navigation and total expirations.
- **YouTube Ad Blocking & Duck Player**: Hides YouTube ad banners and overlays, supports session-scoped ("Disable Until Relaunch") and persistent toggles, and offers distraction-free Duck Player (`Always`, `Ask Every Time`, `Never`).
- **Sponsor Segment Skip**: Configurable sponsor segment skipping (`Ask to Skip`, `Always` with Undo Skip, `Never`) on YouTube and Duck Player.
- **Multi-Tab Switcher & Fire Clearing**: Grid/list tab switcher, one-tap Fire button ("Delete This Tab" / "Delete All") with Fireproof Sites cookie preservation, Bookmarks & Favorites, and searchable History.

## Building

```bash
./gradlew assembleDebug
```
