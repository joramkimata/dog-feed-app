package tz.co.izwebgroup.dogfeed.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import tz.co.izwebgroup.dogfeed.data.notifications.FeedingNotifier
import tz.co.izwebgroup.dogfeed.data.repository.PetRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.QuietHoursStore
import tz.co.izwebgroup.dogfeed.domain.ReminderScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Receives a schedule's exact alarm and posts the feeding reminder.
 *
 * The plain firing also arms the next occurrence right away ([ReminderScheduler.reschedule])
 * so reminders keep flowing without an app start; the snooze firing
 * ([AndroidReminderScheduler.ACTION_SNOOZE_FIRED]) re-posts only — the next
 * occurrence alarm is already armed from the original firing, and a snooze
 * alarm has its own PendingIntent that never clobbers it.
 *
 * Schedules deleted or disabled after their alarm was armed still fire here;
 * they are ignored.
 */
@AndroidEntryPoint
class FeedingAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var scheduleRepository: ScheduleRepository

    @Inject
    lateinit var petRepository: PetRepository

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    @Inject
    lateinit var feedingNotifier: FeedingNotifier

    @Inject
    lateinit var quietHoursStore: QuietHoursStore

    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getLongExtra(AndroidReminderScheduler.EXTRA_SCHEDULE_ID, -1L)
        if (scheduleId < 0) return
        val snoozed = intent.action == AndroidReminderScheduler.ACTION_SNOOZE_FIRED

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val schedule = scheduleRepository.getSchedule(scheduleId)
                if (schedule == null || !schedule.enabled) return@launch
                // Quiet hours (T3.5): the scheduler never arms a quiet
                // schedule, but an alarm armed before a quiet-hours edit
                // could still land here — suppress it as a second line of
                // defence. reschedule() re-checks the window and stays
                // disarmed until the schedule's time leaves it. Snoozes of
                // non-quiet meals still fire: the user asked for them.
                if (quietHoursStore.observe().first().contains(schedule.timeOfDay)) {
                    reminderScheduler.reschedule(scheduleId)
                    return@launch
                }
                val pet = petRepository.getPet(schedule.petId) ?: return@launch
                feedingNotifier.postReminder(schedule, pet)
                if (!snoozed) {
                    reminderScheduler.reschedule(scheduleId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
