package com.camelo.browser.privacy.brave

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.camelo.browser.CameloApplication
import kotlinx.coroutines.flow.first

class BraveFilterUpdateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CameloApplication ?: return Result.success()
        val prefs = app.container.preferencesRepository
        val manager = app.container.braveFilterListManager
        val settings = prefs.settingsFlow.first()

        if (!settings.braveAdBlockingEnabled) {
            return Result.success()
        }

        val update = manager.updateLists(
            easyListEnabled = settings.braveEasyListEnabled,
            easyPrivacyEnabled = settings.braveEasyPrivacyEnabled,
            forceNetwork = false,
            lastUpdateAtMs = settings.braveLastFilterUpdateAt,
        )

        if (update.updatedAtMs != null) {
            prefs.setBraveFilterUpdateStatus(
                updatedAtMs = update.updatedAtMs,
                error = update.errorMessage.orEmpty(),
            )
        } else if (!update.errorMessage.isNullOrBlank()) {
            prefs.setBraveFilterUpdateStatus(
                updatedAtMs = settings.braveLastFilterUpdateAt,
                error = update.errorMessage,
            )
        }

        return if (update.succeeded) Result.success() else Result.retry()
    }
}
