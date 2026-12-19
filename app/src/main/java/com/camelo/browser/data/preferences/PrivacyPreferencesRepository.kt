package com.camelo.browser.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.camelo.browser.privacy.brave.BraveAllowlistValidator
import com.camelo.browser.privacy.fingerprint.FingerprintingAllowlist
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionMode
import com.camelo.browser.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

private val Context.privacyDataStore: DataStore<Preferences> by preferencesDataStore(name = "camelo_privacy_prefs")

enum class OmnibarPosition {
    TOP,
    BOTTOM,
}

enum class SearchEngine(val displayName: String, val searchUrlPrefix: String, val homeUrl: String) {
    GOOGLE("Google", "https://www.google.com/search?q=", "https://www.google.com/"),
    STARTPAGE("Startpage", "https://www.startpage.com/do/search?q=", "https://www.startpage.com/"),
    BING("Bing", "https://www.bing.com/search?q=", "https://www.bing.com/"),
    ECOSIA("Ecosia", "https://www.ecosia.org/search?q=", "https://www.ecosia.org/"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=", "https://search.brave.com/"),
}

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    ARABIC("ar"),
}

enum class LayoutDirectionOverride {
    AUTO,
    LTR,
    RTL,
}

enum class CameloPlayerMode {
    ALWAYS,
    ASK_EVERY_TIME,
    NEVER,
}

enum class SegmentSkipMode {
    ASK_TO_SKIP,
    ALWAYS,
    NEVER,
}

enum class YouTubeAdBlockingSetting {
    DEFAULT_ON,
    USER_ENABLED,
    USER_DISABLED,
}

data class PrivacySettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val omnibarPosition: OmnibarPosition = OmnibarPosition.TOP,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val fontSizePercent: Int = 100,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val layoutDirectionOverride: LayoutDirectionOverride = LayoutDirectionOverride.AUTO,
    val trackerBlockingEnabled: Boolean = true,
    val httpsUpgradeEnabled: Boolean = true,
    val stripTrackingParamsEnabled: Boolean = true,
    val gpcEnabled: Boolean = true,
    val adClickAttributionEnabled: Boolean = true,
    val youtubeAdBlockingSetting: YouTubeAdBlockingSetting = YouTubeAdBlockingSetting.DEFAULT_ON,
    val cameloPlayerMode: CameloPlayerMode = CameloPlayerMode.ASK_EVERY_TIME,
    val cameloPlayerOpenInNewTab: Boolean = false,
    val segmentSkipMode: SegmentSkipMode = SegmentSkipMode.ASK_TO_SKIP,
    val autoClearOnExit: Boolean = false,
    val encryptedUpgradesCount: Int = 0,
    val adAttributionCount: Int = 0,
    val smartNewsMode: Boolean = true,
    val releaseNotificationsEnabled: Boolean = false,
    val lastNotifiedReleaseTag: String = "",
    val lastCheckedReleaseAt: Long = 0L,
    val braveAdBlockingEnabled: Boolean = true,
    val braveEasyListEnabled: Boolean = true,
    val braveEasyPrivacyEnabled: Boolean = true,
    val braveAllowlist: Set<String> = emptySet(),
    val braveBlockedCount: Int = 0,
    val braveLastFilterUpdateAt: Long = 0L,
    val braveLastFilterError: String = "",
    val fingerprintingProtectionMode: FingerprintingProtectionMode = FingerprintingProtectionMode.STANDARD,
    val fingerprintingAllowlist: Set<String> = emptySet(),
    val translationConsentGranted: Boolean = false,
    val galleryAutoAddDownloads: Boolean = false,
    val galleryAutoPlayNext: Boolean = true,
    val showNewsOnHome: Boolean = true,
    val newsCollapsed: Boolean = false,
    val useEasternArabicDigits: Boolean = false,
    val shortcutOrder: List<String> = emptyList(),
    val animatedBackgroundEnabled: Boolean = true,
    val pauseMotionOnPowerSave: Boolean = true,
)

class PrivacyPreferencesRepository(private val context: Context) {
    private val dataStore = context.privacyDataStore

    // Session-scoped "Disable Until Relaunch" state for YouTube Ad Blocking
    private val _adBlockingDisabledUntilRelaunch = MutableStateFlow(false)
    val adBlockingDisabledUntilRelaunch: StateFlow<Boolean> = _adBlockingDisabledUntilRelaunch.asStateFlow()

    val settingsFlow: Flow<PrivacySettings> = dataStore.data.map { prefs ->
        PrivacySettings(
            themeMode = prefs[KEY_THEME]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.SYSTEM,
            omnibarPosition = prefs[KEY_OMNIBAR_POSITION]?.let { runCatching { OmnibarPosition.valueOf(it) }.getOrNull() }
                ?: OmnibarPosition.TOP,
            searchEngine = prefs[KEY_SEARCH_ENGINE]?.let { runCatching { SearchEngine.valueOf(it) }.getOrNull() }
                ?: SearchEngine.GOOGLE,
            fontSizePercent = (prefs[KEY_FONT_SIZE_PERCENT] ?: 100).coerceIn(85, 130),
            appLanguage = prefs[KEY_APP_LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.SYSTEM,
            layoutDirectionOverride = prefs[KEY_LAYOUT_DIR]?.let { runCatching { LayoutDirectionOverride.valueOf(it) }.getOrNull() }
                ?: LayoutDirectionOverride.AUTO,
            trackerBlockingEnabled = prefs[KEY_TRACKER_BLOCKING] ?: true,
            httpsUpgradeEnabled = prefs[KEY_HTTPS_UPGRADE] ?: true,
            stripTrackingParamsEnabled = prefs[KEY_STRIP_PARAMS] ?: true,
            gpcEnabled = prefs[KEY_GPC] ?: true,
            adClickAttributionEnabled = prefs[KEY_AD_CLICK_ATTRIBUTION] ?: true,
            youtubeAdBlockingSetting = prefs[KEY_YT_AD_BLOCKING]?.let {
                runCatching { YouTubeAdBlockingSetting.valueOf(it) }.getOrNull()
            } ?: YouTubeAdBlockingSetting.DEFAULT_ON,
            cameloPlayerMode = (prefs[KEY_CAMELO_PLAYER_MODE] ?: prefs[KEY_LEGACY_PLAYER_MODE])?.let {
                runCatching { CameloPlayerMode.valueOf(it) }.getOrNull()
            } ?: CameloPlayerMode.ASK_EVERY_TIME,
            cameloPlayerOpenInNewTab = prefs[KEY_CAMELO_PLAYER_NEW_TAB]
                ?: prefs[KEY_LEGACY_PLAYER_NEW_TAB]
                ?: false,
            segmentSkipMode = prefs[KEY_SEGMENT_SKIP_MODE]?.let {
                runCatching { SegmentSkipMode.valueOf(it) }.getOrNull()
            } ?: SegmentSkipMode.ASK_TO_SKIP,
            autoClearOnExit = prefs[KEY_AUTO_CLEAR] ?: false,
            encryptedUpgradesCount = prefs[KEY_ENCRYPTED_COUNT] ?: 0,
            adAttributionCount = prefs[KEY_AD_ATTR_COUNT] ?: 0,
            smartNewsMode = prefs[KEY_SMART_NEWS_MODE] ?: true,
            releaseNotificationsEnabled = prefs[KEY_RELEASE_NOTIFICATIONS] ?: false,
            lastNotifiedReleaseTag = prefs[KEY_LAST_RELEASE_TAG] ?: "",
            lastCheckedReleaseAt = prefs[KEY_LAST_RELEASE_CHECK_AT]?.toLongOrNull() ?: 0L,
            braveAdBlockingEnabled = prefs[KEY_BRAVE_ENABLED] ?: true,
            braveEasyListEnabled = prefs[KEY_BRAVE_EASYLIST_ENABLED] ?: true,
            braveEasyPrivacyEnabled = prefs[KEY_BRAVE_EASYPRIVACY_ENABLED] ?: true,
            braveAllowlist = prefs[KEY_BRAVE_ALLOWLIST]
                ?.mapNotNull { BraveAllowlistValidator.normalizeHost(it) }
                ?.toSet()
                ?: emptySet(),
            braveBlockedCount = prefs[KEY_BRAVE_BLOCKED_COUNT] ?: 0,
            braveLastFilterUpdateAt = prefs[KEY_BRAVE_LAST_UPDATE_AT]?.toLongOrNull() ?: 0L,
            braveLastFilterError = prefs[KEY_BRAVE_LAST_ERROR] ?: "",
            fingerprintingProtectionMode = prefs[KEY_FP_MODE]?.let {
                runCatching { FingerprintingProtectionMode.valueOf(it) }.getOrNull()
            } ?: FingerprintingProtectionMode.STANDARD,
            fingerprintingAllowlist = prefs[KEY_FP_ALLOWLIST]
                ?.mapNotNull { FingerprintingAllowlist.normalizeHost(it) }
                ?.toSet()
                ?: emptySet(),
            translationConsentGranted = prefs[KEY_TRANSLATION_CONSENT] ?: false,
            galleryAutoAddDownloads = prefs[KEY_GALLERY_AUTO_ADD] ?: false,
            galleryAutoPlayNext = prefs[KEY_GALLERY_AUTO_PLAY_NEXT] ?: true,
            showNewsOnHome = prefs[KEY_SHOW_NEWS_ON_HOME] ?: true,
            newsCollapsed = prefs[KEY_NEWS_COLLAPSED] ?: false,
            useEasternArabicDigits = prefs[KEY_EASTERN_ARABIC_DIGITS] ?: false,
            shortcutOrder = prefs[KEY_SHORTCUT_ORDER]
                ?.split("|")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList(),
            animatedBackgroundEnabled = prefs[KEY_ANIMATED_BG_ENABLED] ?: true,
            pauseMotionOnPowerSave = prefs[KEY_PAUSE_MOTION_POWER_SAVE] ?: true,
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { it[KEY_THEME] = mode.name }
    }

    suspend fun setOmnibarPosition(position: OmnibarPosition) {
        dataStore.edit { it[KEY_OMNIBAR_POSITION] = position.name }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        dataStore.edit { it[KEY_SEARCH_ENGINE] = engine.name }
    }

    suspend fun setFontSizePercent(percent: Int) {
        dataStore.edit { it[KEY_FONT_SIZE_PERCENT] = percent.coerceIn(85, 130) }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_APP_LANGUAGE] = language.name }
    }

    suspend fun setLayoutDirectionOverride(override: LayoutDirectionOverride) {
        dataStore.edit { it[KEY_LAYOUT_DIR] = override.name }
    }

    suspend fun setTrackerBlocking(enabled: Boolean) {
        dataStore.edit { it[KEY_TRACKER_BLOCKING] = enabled }
    }

    suspend fun setHttpsUpgrade(enabled: Boolean) {
        dataStore.edit { it[KEY_HTTPS_UPGRADE] = enabled }
    }

    suspend fun setStripTrackingParams(enabled: Boolean) {
        dataStore.edit { it[KEY_STRIP_PARAMS] = enabled }
    }

    suspend fun setGpcEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_GPC] = enabled }
    }

    suspend fun setAdClickAttribution(enabled: Boolean) {
        dataStore.edit { it[KEY_AD_CLICK_ATTRIBUTION] = enabled }
    }

    suspend fun setYouTubeAdBlockingEnabled(enabled: Boolean) {
        _adBlockingDisabledUntilRelaunch.value = false
        dataStore.edit {
            it[KEY_YT_AD_BLOCKING] = if (enabled) {
                YouTubeAdBlockingSetting.USER_ENABLED.name
            } else {
                YouTubeAdBlockingSetting.USER_DISABLED.name
            }
        }
    }

    fun disableYouTubeAdBlockingUntilRelaunch() {
        _adBlockingDisabledUntilRelaunch.value = true
    }

    suspend fun setCameloPlayerMode(mode: CameloPlayerMode) {
        dataStore.edit { it[KEY_CAMELO_PLAYER_MODE] = mode.name }
    }

    suspend fun setCameloPlayerOpenInNewTab(enabled: Boolean) {
        dataStore.edit { it[KEY_CAMELO_PLAYER_NEW_TAB] = enabled }
    }

    suspend fun setSegmentSkipMode(mode: SegmentSkipMode) {
        dataStore.edit { it[KEY_SEGMENT_SKIP_MODE] = mode.name }
    }

    suspend fun setAutoClearOnExit(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_CLEAR] = enabled }
    }

    suspend fun incrementEncryptedUpgrades() {
        dataStore.edit { prefs ->
            prefs[KEY_ENCRYPTED_COUNT] = (prefs[KEY_ENCRYPTED_COUNT] ?: 0) + 1
        }
    }

    suspend fun incrementAdAttributionCount() {
        dataStore.edit { prefs ->
            prefs[KEY_AD_ATTR_COUNT] = (prefs[KEY_AD_ATTR_COUNT] ?: 0) + 1
        }
    }

    suspend fun setSmartNewsMode(enabled: Boolean) {
        dataStore.edit { it[KEY_SMART_NEWS_MODE] = enabled }
    }

    suspend fun setReleaseNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_RELEASE_NOTIFICATIONS] = enabled }
    }

    suspend fun setLastNotifiedReleaseTag(tag: String) {
        dataStore.edit { it[KEY_LAST_RELEASE_TAG] = tag }
    }

    suspend fun setLastCheckedReleaseAt(timestampMs: Long) {
        dataStore.edit { it[KEY_LAST_RELEASE_CHECK_AT] = timestampMs.toString() }
    }

    suspend fun setBraveAdBlockingEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_BRAVE_ENABLED] = enabled }
    }

    suspend fun setBraveEasyListEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_BRAVE_EASYLIST_ENABLED] = enabled }
    }

    suspend fun setBraveEasyPrivacyEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_BRAVE_EASYPRIVACY_ENABLED] = enabled }
    }

    suspend fun addBraveAllowlistHost(rawHost: String): String? {
        val normalized = BraveAllowlistValidator.normalizeHost(rawHost) ?: return null
        dataStore.edit { prefs ->
            val current = prefs[KEY_BRAVE_ALLOWLIST] ?: emptySet()
            prefs[KEY_BRAVE_ALLOWLIST] = current + normalized
        }
        return normalized
    }

    suspend fun removeBraveAllowlistHost(host: String) {
        val normalized = BraveAllowlistValidator.normalizeHost(host) ?: host.lowercase()
        dataStore.edit { prefs ->
            val current = prefs[KEY_BRAVE_ALLOWLIST] ?: emptySet()
            prefs[KEY_BRAVE_ALLOWLIST] = current - normalized
        }
    }

    suspend fun incrementBraveBlockedCount() {
        dataStore.edit { prefs ->
            prefs[KEY_BRAVE_BLOCKED_COUNT] = (prefs[KEY_BRAVE_BLOCKED_COUNT] ?: 0) + 1
        }
    }

    suspend fun setBraveFilterUpdateStatus(updatedAtMs: Long, error: String) {
        dataStore.edit { prefs ->
            if (updatedAtMs > 0L) {
                prefs[KEY_BRAVE_LAST_UPDATE_AT] = updatedAtMs.toString()
            }
            prefs[KEY_BRAVE_LAST_ERROR] = error
        }
    }

    suspend fun resetBraveDefaults() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_BRAVE_ENABLED)
            prefs.remove(KEY_BRAVE_EASYLIST_ENABLED)
            prefs.remove(KEY_BRAVE_EASYPRIVACY_ENABLED)
            prefs.remove(KEY_BRAVE_ALLOWLIST)
            prefs.remove(KEY_BRAVE_BLOCKED_COUNT)
            prefs.remove(KEY_BRAVE_LAST_UPDATE_AT)
            prefs.remove(KEY_BRAVE_LAST_ERROR)
        }
    }

    suspend fun setFingerprintingProtectionMode(mode: FingerprintingProtectionMode) {
        dataStore.edit { it[KEY_FP_MODE] = mode.name }
    }

    suspend fun addFingerprintingAllowlistHost(rawHost: String): String? {
        val normalized = FingerprintingAllowlist.normalizeHost(rawHost) ?: return null
        dataStore.edit { prefs ->
            val current = prefs[KEY_FP_ALLOWLIST] ?: emptySet()
            prefs[KEY_FP_ALLOWLIST] = current + normalized
        }
        return normalized
    }

    suspend fun removeFingerprintingAllowlistHost(host: String) {
        val normalized = FingerprintingAllowlist.normalizeHost(host) ?: host.lowercase()
        dataStore.edit { prefs ->
            val current = prefs[KEY_FP_ALLOWLIST] ?: emptySet()
            prefs[KEY_FP_ALLOWLIST] = current - normalized
        }
    }

    suspend fun resetFingerprintingDefaults() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_FP_MODE)
            prefs.remove(KEY_FP_ALLOWLIST)
        }
    }

    suspend fun setTranslationConsentGranted(granted: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_TRANSLATION_CONSENT] = granted
        }
    }

    suspend fun setGalleryAutoAddDownloads(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_GALLERY_AUTO_ADD] = enabled
        }
    }

    suspend fun setGalleryAutoPlayNext(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_GALLERY_AUTO_PLAY_NEXT] = enabled
        }
    }

    suspend fun setShowNewsOnHome(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SHOW_NEWS_ON_HOME] = enabled
        }
    }

    suspend fun setNewsCollapsed(collapsed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_NEWS_COLLAPSED] = collapsed
        }
    }

    suspend fun setUseEasternArabicDigits(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_EASTERN_ARABIC_DIGITS] = enabled
        }
    }

    suspend fun setShortcutOrder(orderedUrls: List<String>) {
        dataStore.edit { prefs ->
            prefs[KEY_SHORTCUT_ORDER] = orderedUrls.joinToString("|")
        }
    }

    suspend fun setAnimatedBackgroundEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ANIMATED_BG_ENABLED] = enabled
        }
    }

    suspend fun setPauseMotionOnPowerSave(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_PAUSE_MOTION_POWER_SAVE] = enabled
        }
    }

    companion object {
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_OMNIBAR_POSITION = stringPreferencesKey("omnibar_position")
        private val KEY_SEARCH_ENGINE = stringPreferencesKey("search_engine")
        private val KEY_FONT_SIZE_PERCENT = intPreferencesKey("font_size_percent")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_LAYOUT_DIR = stringPreferencesKey("layout_direction_override")
        private val KEY_TRACKER_BLOCKING = booleanPreferencesKey("tracker_blocking")
        private val KEY_HTTPS_UPGRADE = booleanPreferencesKey("https_upgrade")
        private val KEY_STRIP_PARAMS = booleanPreferencesKey("strip_tracking_params")
        private val KEY_GPC = booleanPreferencesKey("gpc_enabled")
        private val KEY_AD_CLICK_ATTRIBUTION = booleanPreferencesKey("ad_click_attribution")
        private val KEY_YT_AD_BLOCKING = stringPreferencesKey("yt_ad_blocking")
        private val KEY_CAMELO_PLAYER_MODE = stringPreferencesKey("camelo_player_mode")
        private val KEY_CAMELO_PLAYER_NEW_TAB = booleanPreferencesKey("camelo_player_new_tab")
        private val KEY_LEGACY_PLAYER_MODE = stringPreferencesKey("duck_player_mode")
        private val KEY_LEGACY_PLAYER_NEW_TAB = booleanPreferencesKey("duck_player_new_tab")
        private val KEY_SEGMENT_SKIP_MODE = stringPreferencesKey("segment_skip_mode")
        private val KEY_AUTO_CLEAR = booleanPreferencesKey("auto_clear_on_exit")
        private val KEY_ENCRYPTED_COUNT = intPreferencesKey("encrypted_upgrades_count")
        private val KEY_AD_ATTR_COUNT = intPreferencesKey("ad_attribution_count")
        private val KEY_SMART_NEWS_MODE = booleanPreferencesKey("smart_news_mode")
        private val KEY_RELEASE_NOTIFICATIONS = booleanPreferencesKey("release_notifications_enabled")
        private val KEY_LAST_RELEASE_TAG = stringPreferencesKey("last_notified_release_tag")
        private val KEY_LAST_RELEASE_CHECK_AT = stringPreferencesKey("last_checked_release_at")
        private val KEY_BRAVE_ENABLED = booleanPreferencesKey("brave_adblock_enabled")
        private val KEY_BRAVE_EASYLIST_ENABLED = booleanPreferencesKey("brave_easylist_enabled")
        private val KEY_BRAVE_EASYPRIVACY_ENABLED = booleanPreferencesKey("brave_easyprivacy_enabled")
        private val KEY_BRAVE_ALLOWLIST = stringSetPreferencesKey("brave_allowlist_hosts")
        private val KEY_BRAVE_BLOCKED_COUNT = intPreferencesKey("brave_blocked_count")
        private val KEY_BRAVE_LAST_UPDATE_AT = stringPreferencesKey("brave_last_filter_update_at")
        private val KEY_BRAVE_LAST_ERROR = stringPreferencesKey("brave_last_filter_error")
        private val KEY_FP_MODE = stringPreferencesKey("fp_protection_mode")
        private val KEY_FP_ALLOWLIST = stringSetPreferencesKey("fp_allowlist_hosts")
        private val KEY_TRANSLATION_CONSENT = booleanPreferencesKey("translation_external_consent")
        private val KEY_GALLERY_AUTO_ADD = booleanPreferencesKey("gallery_auto_add_downloads")
        private val KEY_GALLERY_AUTO_PLAY_NEXT = booleanPreferencesKey("gallery_auto_play_next")
        private val KEY_SHOW_NEWS_ON_HOME = booleanPreferencesKey("show_news_on_home")
        private val KEY_NEWS_COLLAPSED = booleanPreferencesKey("news_collapsed")
        private val KEY_EASTERN_ARABIC_DIGITS = booleanPreferencesKey("use_eastern_arabic_digits")
        private val KEY_SHORTCUT_ORDER = stringPreferencesKey("shortcut_order")
        private val KEY_ANIMATED_BG_ENABLED = booleanPreferencesKey("animated_background_enabled")
        private val KEY_PAUSE_MOTION_POWER_SAVE = booleanPreferencesKey("pause_motion_on_power_save")
    }
}
