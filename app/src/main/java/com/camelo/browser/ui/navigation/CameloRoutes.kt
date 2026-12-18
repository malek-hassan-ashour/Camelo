package com.camelo.browser.ui.navigation

import kotlinx.serialization.Serializable

enum class PrimaryTab {
    HOME,
    TABS,
    BOOKMARKS,
    DOWNLOADS,
}

@Serializable
object BrowserRoute

@Serializable
object TabSwitcherRoute

@Serializable
object BookmarksRoute

@Serializable
object DownloadsRoute

@Serializable
object PrivacyCenterRoute

@Serializable
object SettingsRoute

@Serializable
object AdBlockingSettingsRoute

@Serializable
object CameloPlayerSettingsRoute

@Serializable
object FireproofSitesRoute

@Serializable
object ReaderModeRoute

@Serializable
object PasswordVaultRoute

@Serializable
object AppearanceRoute
