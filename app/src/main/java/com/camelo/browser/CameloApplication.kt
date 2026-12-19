package com.camelo.browser

import android.app.Application
import com.camelo.browser.data.downloads.DownloadController
import com.camelo.browser.data.local.CameloDatabase
import com.camelo.browser.data.local.CameloRepository
import com.camelo.browser.data.news.NewsRepository
import com.camelo.browser.data.preferences.PrivacyPreferencesRepository
import com.camelo.browser.data.updates.GitHubReleaseManager
import com.camelo.browser.gallery.GalleryRepository
import com.camelo.browser.gallery.GalleryStorageManager
import com.camelo.browser.privacy.AdClickAttributionManager
import com.camelo.browser.privacy.brave.BraveAdblockEngine
import com.camelo.browser.privacy.brave.BraveFilterListManager
import com.camelo.browser.privacy.fingerprint.FingerprintingProtectionManager
import com.camelo.browser.security.EncryptedPasswordVault
import com.camelo.browser.translation.LanguagePackManager
import com.camelo.browser.translation.TranslationInjector
import com.camelo.browser.translation.TranslationManager
import com.camelo.browser.datausage.DataUsageNotifier
import com.camelo.browser.datausage.DataUsagePreferencesRepository
import com.camelo.browser.datausage.DataUsageRepository
import kotlinx.coroutines.flow.first

class AppContainer(application: Application) {
    val database: CameloDatabase = CameloDatabase.getInstance(application)
    val repository: CameloRepository = CameloRepository(database.cameloDao())
    val preferencesRepository: PrivacyPreferencesRepository = PrivacyPreferencesRepository(application)
    val dataUsagePreferences: DataUsagePreferencesRepository = DataUsagePreferencesRepository(application)
    val dataUsageNotifier: DataUsageNotifier = DataUsageNotifier(application)
    val dataUsageRepository: DataUsageRepository = DataUsageRepository(
        dao = database.dataUsageDao(),
        preferences = dataUsagePreferences,
        notifier = dataUsageNotifier,
    )
    val galleryStorageManager: GalleryStorageManager = GalleryStorageManager(application)
    val galleryRepository: GalleryRepository = GalleryRepository(database.galleryDao(), galleryStorageManager)
    val adClickAttributionManager: AdClickAttributionManager = AdClickAttributionManager()
    val downloadController: DownloadController = DownloadController(
        context = application,
        repository = repository,
        onDownloadCompleted = { completed ->
            val autoAdd = runCatching {
                preferencesRepository.settingsFlow.first().galleryAutoAddDownloads
            }.getOrDefault(false)
            if (autoAdd) {
                galleryRepository.registerCompletedDownload(completed, copyToPrivateStorage = false)
            }
        },
        onDownloadBytesDelta = { deltaBytes ->
            dataUsageRepository.recordDownloadBytes(deltaBytes)
        },
    )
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
