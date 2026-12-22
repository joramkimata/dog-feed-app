package tz.co.izwebgroup.dogfeed.data.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Schedules [ReconcileFeedingWorker] twice over, both idempotent:
 * a daily periodic pass, and a one-time pass per app start. The one-time
 * enqueue is what heals the force-stop edge — force-stop cancels the app's
 * WorkManager jobs (and alarms) OS-side, so the next start must re-arm both.
 * Called from `DogFeedApplication.onCreate` after seeding and rescheduling.
 */
object FeedingReconcileWork {
    private const val PERIODIC_NAME = "reconcile-missed-feedings-daily"
    private const val ONE_TIME_NAME = "reconcile-missed-feedings-start"

    fun enqueue(context: Context) {
        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_NAME,
            // KEEP: a later start must not reset the daily interval.
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReconcileFeedingWorker>(1, TimeUnit.DAYS).build(),
        )
        workManager.enqueueUniqueWork(
            ONE_TIME_NAME,
            // REPLACE: every start wants a fresh pass, even after a failure.
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ReconcileFeedingWorker>().build(),
        )
    }
}
