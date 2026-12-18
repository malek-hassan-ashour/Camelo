package com.camelo.browser

import android.app.Application
import com.camelo.browser.data.downloads.DownloadController
import com.camelo.browser.data.local.CameloDatabase
import com.camelo.browser.data.local.CameloRepository
import com.camelo.browser.data.news.NewsRepository
import com.camelo.browser.data.preferences.PrivacyPreferencesRepository
import com.camelo.browser.data.updates.GitHubReleaseManager
import com.camelo.browser.privacy.AdClickAttributionManager
import com.camelo.browser.privacy.brave.BraveAdblockEngine
import com.camelo.browser.privacy.brave.BraveFilterListManager
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionManager
import com.camelo.browser.security.EncryptedPasswordVault
import com.camelo.browser.translation.LanguagePackManager
import com.camelo.browser.translation.TranslationInjector
import com.camelo.browser.translation.TranslationManager

class AppContainer(application: Application) {
    val database: CameloDatabase = CameloDatabase.getInstance(application)
    val repository: CameloRepository = CameloRepository(database.cameloDao())
    val preferencesRepository: PrivacyPreferencesRepository = PrivacyPreferencesRepository(application)
    val adClickAttributionManager: AdClickAttributionManager = AdClickAttributionManager()
    val downloadController: DownloadController = DownloadController(application, repository)
    val newsRepository: NewsRepository = NewsRepository()
    val releaseManager: GitHubReleaseManager = GitHubReleaseManager(application)
    val braveAdblockEngine: BraveAdblockEngine = BraveAdblockEngine()
    val braveFilterListManager: BraveFilterListManager = BraveFilterListManager(application, braveAdblockEngine)
    val fingerprintingManager: FingerprintingProtectionManager = FingerprintingProtectionManager(application)
    val passwordVault: EncryptedPasswordVault = EncryptedPasswordVault(application)
    val languagePackManager: LanguagePackManager = LanguagePackManager(application)
    val translationManager: TranslationManager = TranslationManager(
        injector = TranslationInjector(application),
        languagePackManager = languagePackManager,
    )
}

class CameloApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
