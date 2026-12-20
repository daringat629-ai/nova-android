package com.finwise.app.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.finwise.app.FinWiseApp
import com.finwise.app.R
import com.finwise.app.database.TxType
import com.finwise.app.domain.RecurringScheduler
import java.time.LocalDate
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val CHANNEL = "payments"

    fun createChannel(ctx: Context) {
        val ch = NotificationChannel(CHANNEL, "Регулярные платежи", NotificationManager.IMPORTANCE_DEFAULT)
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("finwise_reminders", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun notify(ctx: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher).setContentTitle(title).setContentText(text)
            .setAutoCancel(true).build()
        NotificationManagerCompat.from(ctx).notify(id, n)
    }
}

/** Раз в сутки: создаёт наступившие регулярные операции и напоминает о платежах на завтра/сегодня. */
class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as FinWiseApp
        val repo = app.container.repository
        val today = LocalDate.now()
        repo.processRecurring(today)
        repo.allRecurring().filter { it.active && it.remind && it.type == TxType.EXPENSE }.forEach { r ->
            val next = RecurringScheduler.nextDate(r, today)
            if (next == today.plusDays(1)) {
                ReminderScheduler.notify(applicationContext, r.id.toInt(), "Завтра платёж: ${r.title}",
                    Money.format(r.amount, r.currency) + " — не забудьте оплатить")
            }
        }
        return Result.success()
    }
}
