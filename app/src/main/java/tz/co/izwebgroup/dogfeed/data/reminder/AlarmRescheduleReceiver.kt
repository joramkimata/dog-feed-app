package tz.co.izwebgroup.dogfeed.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import tz.co.izwebgroup.dogfeed.domain.ReminderScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Re-arms every enabled schedule's alarm after a reboot or an app update —
 * the OS clears armed alarms on both events.
 */
@AndroidEntryPoint
class AlarmRescheduleReceiver : BroadcastReceiver() {

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                reminderScheduler.rescheduleAll()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
