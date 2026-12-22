package tz.co.izwebgroup.dogfeed

import android.app.Application
import androidx.work.Configuration
import androidx.hilt.work.HiltWorkerFactory
import tz.co.izwebgroup.dogfeed.data.notifications.FeedingNotifier
import tz.co.izwebgroup.dogfeed.data.seed.SeedDataSource
import tz.co.izwebgroup.dogfeed.data.work.FeedingReconcileWork
import tz.co.izwebgroup.dogfeed.domain.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class DogFeedApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var seedDataSource: SeedDataSource

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    @Inject
    lateinit var feedingNotifier: FeedingNotifier

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Declaring this replaces WorkManager's default initializer, so workers
    // get Hilt injection.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        feedingNotifier.ensureChannel()
        appScope.launch {
            // Demo data for fresh debug installs only; release builds never seed.
            seedDataSource.seedIfEmpty()
            // Reconcile on every start: the OS drops armed alarms on reboot,
            // app update, and force-stop, and seeded schedules bypassed the
            // use cases that would have armed them.
            reminderScheduler.rescheduleAll()
            // Daily MISSED-reconcile pass plus one per start (the one-per-start
            // pass heals force-stop, which cancels this app's jobs OS-side).
            // Enqueued only after seeding: the worker's first pass must not
            // race the debug seed on a fresh install, or it would mark
            // not-yet-seeded occurrences MISSED and duplicate the seed's rows.
            FeedingReconcileWork.enqueue(this@DogFeedApplication)
        }
    }
}
