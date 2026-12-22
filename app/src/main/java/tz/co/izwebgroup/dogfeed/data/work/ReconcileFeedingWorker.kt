package tz.co.izwebgroup.dogfeed.data.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import tz.co.izwebgroup.dogfeed.domain.usecase.ReconcileMissedFeedings
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Daily reconcile pass (T2.4): marks unlogged past-due occurrences MISSED and
 * re-arms every enabled schedule's alarm. WorkManager keeps it alive across
 * app kill and reboot; the same pass also runs once per app start (see
 * [FeedingReconcileWork]) because force-stop cancels this app's WorkManager
 * jobs OS-side. Idempotent — see [ReconcileMissedFeedings].
 */
@HiltWorker
class ReconcileFeedingWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val reconcileMissedFeedings: ReconcileMissedFeedings,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = try {
        val result = reconcileMissedFeedings()
        Log.i(TAG, "reconcile pass done: marked ${result.markedMissed} missed")
        Result.success()
    } catch (e: Exception) {
        Log.w(TAG, "reconcile pass failed; will retry", e)
        Result.retry()
    }

    companion object {
        const val TAG = "ReconcileFeedingWorker"
    }
}
