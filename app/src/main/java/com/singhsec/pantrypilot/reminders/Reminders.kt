package com.singhsec.pantrypilot.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.singhsec.pantrypilot.R
import com.singhsec.pantrypilot.data.PantryDatabase
import com.singhsec.pantrypilot.data.SettingsStore
import com.singhsec.pantrypilot.domain.counted
import com.singhsec.pantrypilot.domain.daysUntil
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Daily expiry + low-stock reminder. No exact alarms, no server. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext).settings.first()
        if (!settings.remindersEnabled) return Result.success()
        val items = PantryDatabase.get(applicationContext).pantry().allOnce()
        // Recently expired through the reminder window — not items expired
        // months ago nagging every single day.
        val expiring = items.filter {
            val d = daysUntil(it.expiryEpochDay)
            d != null && d in -3..settings.reminderDaysBefore.toLong()
        }.sortedBy { it.expiryEpochDay }
        val expiringNames = expiring.map { it.name }.toSet()
        val low = items.filter {
            it.lowThreshold > 0 && it.quantity <= it.lowThreshold && it.name !in expiringNames
        }
        if (expiring.isEmpty() && low.isEmpty()) return Result.success()

        val channelId = "pantry_reminders"
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(channelId, "Expiry reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val lines = mutableListOf<String>()
        expiring.take(4).forEach { lines += "Use first: ${it.name}" }
        if (low.isNotEmpty()) lines += "Low stock: ${low.take(3).joinToString { it.name }}"
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(
                when {
                    expiring.isNotEmpty() -> "${counted(expiring.size, "item")} to use soon"
                    else -> "Shopping list heads-up"
                })
            .setContentText(lines.firstOrNull() ?: "")
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
            .setAutoCancel(true)
            .setContentIntent(android.app.PendingIntent.getActivity(
                applicationContext, 0,
                android.content.Intent(applicationContext,
                    com.singhsec.pantrypilot.MainActivity::class.java),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE))
            .build()
        if (ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED) {
            NotificationManagerCompat.from(applicationContext).notify(1001, notification)
        }
        return Result.success()
    }
}

object Reminders {
    private const val WORK_NAME = "pantry_daily_reminder"
    /**
     * KEEP by default: schedule() is called on every app launch and after edits,
     * and UPDATE would keep pushing the next run out, starving reminders.
     * Pass replace=true only when reminder settings actually change.
     */
    fun schedule(context: Context, replace: Boolean = false) {
        try {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(2, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
            request)
        } catch (_: IllegalStateException) {
            // WorkManager provider unavailable (e.g. unit tests); reminders reschedule on next launch.
        }
    }
    fun cancel(context: Context) {
        try { WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME) }
        catch (_: IllegalStateException) { }
    }
}
