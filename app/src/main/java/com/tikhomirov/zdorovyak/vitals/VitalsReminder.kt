package com.tikhomirov.zdorovyak.vitals

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.tikhomirov.zdorovyak.App
import com.tikhomirov.zdorovyak.MainActivity
import com.tikhomirov.zdorovyak.R
import com.tikhomirov.zdorovyak.data.Settings
import com.tikhomirov.zdorovyak.strength.TrainingReminder
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Утром и вечером в выбранный час: если замера ещё нет, напомнить. Потом ставит себя на завтра. */
class VitalsReminder(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val slot = if (inputData.getString(SLOT) == BpSlot.PM.name) BpSlot.PM else BpSlot.AM
        runCatching {
            val today = LocalDate.now().toEpochDay()
            Vitals.reminder(slot, app.db.vitals().bpOn(today, slot.name).isNotEmpty(), app.db.vitals().glucoseOn(today) != null)
                ?.let { (title, text) -> notify(applicationContext, title, text) }
        }
        schedule(applicationContext, slot, if (slot == BpSlot.AM) app.settings.vitalsAmHour else app.settings.vitalsPmHour)
        return Result.success()
    }

    companion object {
        private const val SLOT = "slot"
        private const val CHANNEL = "vitals"

        fun scheduleAll(ctx: Context, s: Settings) {
            schedule(ctx, BpSlot.AM, s.vitalsAmHour)
            schedule(ctx, BpSlot.PM, s.vitalsPmHour)
        }

        private fun schedule(ctx: Context, slot: BpSlot, hour: Int) {
            val wm = WorkManager.getInstance(ctx)
            val name = "vitals_reminder_${slot.name}"
            if (hour !in 0..23) { wm.cancelUniqueWork(name); return }
            val now = LocalDateTime.now()
            var at = now.toLocalDate().atTime(hour, 0)
            if (!at.isAfter(now.plusMinutes(1))) at = at.plusDays(1)
            wm.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<VitalsReminder>()
                .setInputData(workDataOf(SLOT to slot.name))
                .setInitialDelay(Duration.between(now, at).toMillis(), TimeUnit.MILLISECONDS)
                .build())
        }

        private fun notify(ctx: Context, title: String, text: String) {
            if (!TrainingReminder.canNotify(ctx)) return
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Давление и сахар", NotificationManager.IMPORTANCE_DEFAULT))
            val pi = PendingIntent.getActivity(ctx, 4, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            nm.notify(1004, NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_dumbbell)
                .setContentTitle(title).setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pi).setAutoCancel(true)
                .build())
        }
    }
}
