package com.camelo.browser.data.updates

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.camelo.browser.CameloApplication
import kotlinx.coroutines.flow.first

class ReleaseCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CameloApplication ?: return Result.success()
        val prefs = app.container.preferencesRepository
        val releaseManager = app.container.releaseManager
        val settings = prefs.settingsFlow.first()

        if (!settings.releaseNotificationsEnabled) {
            return Result.success()
        }

        val status = releaseManager.fetchLatestRelease()
        prefs.setLastCheckedReleaseAt(System.currentTimeMillis())

        when (status) {
            is ReleaseCheckStatus.UpdateAvailable -> {
                if (status.release.tagName != settings.lastNotifiedReleaseTag) {
                    val sent = releaseManager.postReleaseNotification(status.release)
                    if (sent) {
                        prefs.setLastNotifiedReleaseTag(status.release.tagName)
                    }
                }
                return Result.success()
            }
            is ReleaseCheckStatus.UpToDate,
            ReleaseCheckStatus.NoReleasesYet -> return Result.success()
            is ReleaseCheckStatus.Error -> return Result.retry()
            ReleaseCheckStatus.Idle,
            ReleaseCheckStatus.Checking -> return Result.success()
        }
    }
}
