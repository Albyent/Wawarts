package app.wawarts.platform

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val CHANNEL_ID = "wawarts_due_reminders"
    const val WORK_NAME = "wawarts_daily_due_reminder"
    internal const val NOTIFICATION_ID = 2001

    fun createNotificationChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Due-Date Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Offline alerts for upcoming loan and recurring bill due dates"
        }
        manager.createNotificationChannel(channel)
    }

    fun syncSchedule(
        context: Context,
        enabled: Boolean,
        hourOfDay: Int = 9,
        forceUpdate: Boolean = false
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }

        val safeHour = hourOfDay.coerceIn(0, 23)
        val now = ZonedDateTime.now()
        var nextTrigger = now.withHour(safeHour).withMinute(0).withSecond(0).withNano(0)
        if (!nextTrigger.isAfter(now)) {
            nextTrigger = nextTrigger.plusDays(1)
        }
        val initialDelayMs = Duration.between(now, nextTrigger).toMillis().coerceAtLeast(0L)

        val request = PeriodicWorkRequestBuilder<DueDateReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .build()

        val policy = if (forceUpdate) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            policy,
            request
        )
    }
}
