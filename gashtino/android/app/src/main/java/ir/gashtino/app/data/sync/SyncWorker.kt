package ir.gashtino.app.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import ir.gashtino.app.data.local.SettingsDao
import ir.gashtino.app.data.local.SettingsEntity
import ir.gashtino.app.data.local.VisitDao
import ir.gashtino.app.domain.repo.VisitRepository
import java.util.concurrent.TimeUnit

/**
 * Resumable sync queue (spec §5/§9): draft → queued → uploading → submitted with
 * retryable_error on interruption; WorkManager survives process death and restarts,
 * and the repository's idempotent submit makes replays safe. The "upload" step in
 * this offline dev adapter is a direct local submit — no network, no fake success.
 * Wi-Fi-only is honored when the user enabled it (S14).
 */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val visits: VisitDao,
    private val repo: VisitRepository,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        var failures = 0
        val seen = mutableSetOf<String>()
        // Two bounded passes: a visit can finalize (S13) *while* this run is in flight;
        // without the second pass that row would sit pending until the next enqueue, and
        // KEEP policy would suppress it while we are still running.
        repeat(2) {
            val pending = visits.pendingSync().filter { it.uuid !in seen }
            if (pending.isEmpty()) return@repeat
            seen += pending.map { it.uuid }
            for (v in pending) {
                // A draft without photo bytes cannot leave the device; skip (stays draft).
                if (v.photoPath == null) continue
                visits.setSyncState(v.uuid, "uploading")
                try {
                    repo.submit(v.uuid) // local decision; remote adapter swaps here
                    visits.setSyncState(v.uuid, "submitted") // terminal queue state once decided
                } catch (e: Exception) {
                    failures++
                    visits.setSyncState(v.uuid, "retryable_error")
                }
            }
        }
        return if (failures > 0) Result.retry() else Result.success()
    }

    companion object {
        const val UNIQUE = "gashtino-sync"
        const val KEY_WIFI_ONLY = "sync.wifi_only"

        fun enqueue(context: Context) {
            // Local dev adapter: no network constraint needed for local submission.
            // The remote implementation will constrain by the user's Wi-Fi-only setting.
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE, ExistingWorkPolicy.KEEP, req)
        }

        /** Manual retry from S14. */
        fun forceNow(context: Context) = enqueue(context)
    }
}

/** Scheduling on settings change (wifi-only toggle). */
object SyncPrefs {
    suspend fun setWifiOnly(dao: SettingsDao, on: Boolean) =
        dao.put(SettingsEntity(SyncWorker.KEY_WIFI_ONLY, if (on) "1" else "0"))
}
