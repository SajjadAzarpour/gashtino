package ir.gashtino.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import ir.gashtino.app.data.local.ContentSeeder
import ir.gashtino.app.data.local.SettingsDao
import ir.gashtino.app.data.sync.LocalReminderScheduler
import ir.gashtino.app.data.sync.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class GashtinoApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var seeder: ContentSeeder
    @Inject lateinit var settings: SettingsDao
    @Inject lateinit var memories: ir.gashtino.app.domain.repo.MemoryRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            seeder.seedIfNeeded()
            LocalReminderScheduler.restore(this@GashtinoApp, settings)
            // Date capsules unlock when their moment passes: sweep expired ones.
            val now = System.currentTimeMillis()
            memories.expiredLockedCapsules(now).forEach { memories.unlock(it.id) }
            // Re-attempt any interrupted local evaluation on boot (spec §9).
            SyncWorker.enqueue(this@GashtinoApp)
        }
    }
}
