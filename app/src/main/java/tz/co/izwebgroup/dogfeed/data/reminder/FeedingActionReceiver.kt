package tz.co.izwebgroup.dogfeed.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.notifications.FeedingNotifier
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.ReminderScheduler
import tz.co.izwebgroup.dogfeed.domain.usecase.LogFeed
import tz.co.izwebgroup.dogfeed.domain.usecase.LogFeedRequest
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Handles the reminder notification's action buttons (T2.3):
 * - **Feed now**: writes a FED log through [LogFeed] (whose
 *   [ReminderScheduler.onFeedLogged] call consumes the occurrence's alarm and
 *   arms the next one), then dismisses the notification.
 * - **Snooze 15m**: arms the one-shot snooze alarm and dismisses; the
 *   occurrence alarm is untouched.
 */
@AndroidEntryPoint
class FeedingActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var scheduleRepository: ScheduleRepository

    @Inject
    lateinit var logFeed: LogFeed

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    @Inject
    lateinit var feedingNotifier: FeedingNotifier

    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getLongExtra(AndroidReminderScheduler.EXTRA_SCHEDULE_ID, -1L)
        if (scheduleId < 0) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    ACTION_FEED_NOW -> {
                        val schedule = scheduleRepository.getSchedule(scheduleId)
                        if (schedule != null) {
                            logFeed(
                                LogFeedRequest(
                                    scheduleId = schedule.id,
                                    petId = schedule.petId,
                                    status = FeedingStatus.FED,
                                ),
                            )
                        }
                        feedingNotifier.cancel(scheduleId)
                    }

                    ACTION_SNOOZE -> {
                        reminderScheduler.snooze(scheduleId)
                        feedingNotifier.cancel(scheduleId)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_FEED_NOW = "tz.co.izwebgroup.dogfeed.action.FEED_NOW"
        const val ACTION_SNOOZE = "tz.co.izwebgroup.dogfeed.action.SNOOZE"
    }
}
