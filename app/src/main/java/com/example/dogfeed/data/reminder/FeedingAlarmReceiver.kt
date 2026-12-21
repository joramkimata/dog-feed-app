package com.example.dogfeed.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Receives a schedule's exact alarm. T2.3 turns this into the feeding
 * notification (look up the schedule + pet, post the reminder); until then
 * it logs the firing so the alarm engine is verifiable end to end.
 *
 * Schedules deleted after their alarm was armed still fire here; unknown
 * ids are ignored.
 */
class FeedingAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getLongExtra(AndroidReminderScheduler.EXTRA_SCHEDULE_ID, -1L)
        Log.i(TAG, "Feeding alarm fired for schedule $scheduleId")
        // TODO(T2.3): resolve schedule + pet, post the feeding notification.
    }

    private companion object {
        const val TAG = "DogFeedAlarm"
    }
}
