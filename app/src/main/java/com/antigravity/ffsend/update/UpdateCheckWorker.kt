package com.antigravity.ffsend.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.antigravity.ffsend.BuildConfig
import com.antigravity.ffsend.MainActivity
import com.antigravity.ffsend.R
import com.antigravity.ffsend.data.local.PrefsManager

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = PrefsManager(applicationContext)
        return try {
            val result = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
            prefs.lastUpdateCheckMillis = System.currentTimeMillis()
            if (result is UpdateCheckResult.UpdateAvailable) {
                val info = result.info
                if (info.versionName != prefs.skippedUpdateVersion &&
                    info.versionName != prefs.lastNotifiedUpdateVersion
                ) {
                    showUpdateNotification(info)
                    prefs.lastNotifiedUpdateVersion = info.versionName
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun showUpdateNotification(info: AppUpdateInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Aktualizacje aplikacji",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Powiadomienia o nowych wydaniach FFSend na GitHubie"
            }
            manager.createNotificationChannel(channel)
        }

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_SHOW_UPDATE_DIALOG, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Dostępna aktualizacja FFSend ${info.tagName}")
            .setContentText("Dotknij, aby pobrać i zainstalować nową wersję APK")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val WORK_NAME = "ffsend_periodic_update_check_6h"
        const val EXTRA_SHOW_UPDATE_DIALOG = "extra_show_update_dialog"
        private const val CHANNEL_ID = "ffsend_updates"
        private const val NOTIFICATION_ID = 4201
    }
}
