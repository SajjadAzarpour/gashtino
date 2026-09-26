package ir.gashtino.app.data.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import ir.gashtino.app.MainActivity
import ir.gashtino.app.R
import ir.gashtino.app.data.local.SettingsDao
import ir.gashtino.app.data.local.VisitDao
import ir.gashtino.app.domain.repo.UserSession
import java.util.concurrent.TimeUnit

/** Local-only reminder for unfinished visit evaluations. */
@HiltWorker
class LocalReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val settings: SettingsDao,
    private val visits: VisitDao,
    private val session: UserSession,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (settings.get(LocalReminderScheduler.KEY_ENABLED) == "0") return Result.success()
        val pending = visits.pendingSyncCountForUser(session.userId.value)
        if (pending == 0) return Result.success()
        if (ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return Result.success()
        }
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    LocalReminderScheduler.CHANNEL_ID,
                    applicationContext.getString(R.string.notifications),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
        }
        val intent = android.content.Intent(applicationContext, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, LocalReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_gas_bell)
            .setContentTitle(applicationContext.getString(R.string.local_reminder_title))
            .setContentText(applicationContext.getString(R.string.local_reminder_pending, pending))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(LocalReminderScheduler.NOTIFICATION_ID, notification)
        return Result.success()
    }
}

object LocalReminderScheduler {
    const val UNIQUE_WORK = "gashtino-local-reminders"
    const val CHANNEL_ID = "local-reminders"
    const val NOTIFICATION_ID = 4101
    const val KEY_ENABLED = "ui.notifications"

    fun setEnabled(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(UNIQUE_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<LocalReminderWorker>(1, TimeUnit.DAYS).build()
        wm.enqueueUniquePeriodicWork(UNIQUE_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    suspend fun restore(context: Context, settings: SettingsDao) {
        setEnabled(context, settings.get(KEY_ENABLED) != "0")
    }
}
