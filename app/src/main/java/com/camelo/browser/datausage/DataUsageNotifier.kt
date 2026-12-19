package com.camelo.browser.datausage

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.camelo.browser.MainActivity
import com.camelo.browser.R
import com.camelo.browser.data.preferences.AppLanguage
import java.util.Locale

/**
 * Posts one-time-per-cycle mobile data limit warnings at 80% and 100%.
 * Never auto-blocks network traffic.
 */
class DataUsageNotifier(private val context: Context) {

    fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.du_notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.du_notification_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyLimitAlert(
        level: DataUsageAlertLevel,
        usedBytes: Long,
        limitMb: Long,
        easternArabicDigits: Boolean,
        appLanguage: AppLanguage = AppLanguage.SYSTEM,
    ) {
        if (level == DataUsageAlertLevel.NONE) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val localizedContext = resolveLocalizedContext(appLanguage)
        val isArabic = DataUsageFormatter.isArabicLocale(localizedContext)
        ensureChannel()
        val usedFormatted = DataUsageFormatter.formatBytes(usedBytes, easternArabicDigits, isArabic)
        val limitFormatted = DataUsageFormatter.formatLimitLabel(limitMb, easternArabicDigits, isArabic)

        val title = when (level) {
            DataUsageAlertLevel.LIMIT_100 -> localizedContext.getString(R.string.du_notif_100_title)
            DataUsageAlertLevel.WARNING_80 -> localizedContext.getString(R.string.du_notif_80_title)
            DataUsageAlertLevel.NONE -> return
        }
        val body = when (level) {
            DataUsageAlertLevel.LIMIT_100 -> localizedContext.getString(R.string.du_notif_100_body, usedFormatted, limitFormatted)
            DataUsageAlertLevel.WARNING_80 -> localizedContext.getString(R.string.du_notif_80_body, usedFormatted, limitFormatted)
            DataUsageAlertLevel.NONE -> return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DATA_USAGE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_camelo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun resolveLocalizedContext(language: AppLanguage): Context {
        val targetLocale = when (language) {
            AppLanguage.SYSTEM -> return context
            AppLanguage.ENGLISH -> Locale.forLanguageTag("en")
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
        }
        val config = Configuration(context.resources.configuration)
        config.setLocale(targetLocale)
        config.setLayoutDirection(targetLocale)
        return context.createConfigurationContext(config)
    }

    companion object {
        const val CHANNEL_ID = "camelo_data_usage_alerts"
        const val NOTIFICATION_ID = 4401
        const val EXTRA_OPEN_DATA_USAGE = "extra_open_data_usage"
    }
}
