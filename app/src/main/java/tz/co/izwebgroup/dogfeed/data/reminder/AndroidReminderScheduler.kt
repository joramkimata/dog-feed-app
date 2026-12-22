package tz.co.izwebgroup.dogfeed.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.NextTriggerCalculator
import tz.co.izwebgroup.dogfeed.domain.QuietHours
import tz.co.izwebgroup.dogfeed.domain.QuietHoursStore
import tz.co.izwebgroup.dogfeed.domain.ReminderScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The real [ReminderScheduler] behind the T1.2 seam: one exact, while-idle
 * alarm per enabled schedule, armed at the next wall-clock occurrence
 * computed by [NextTriggerCalculator] (never by shifting a previous epoch,
 * so DST stays correct).
 *
 * Permission gating is T2.1's onboarding; if exact alarms are somehow off
 * anyway (e.g. revoked after onboarding), alarms degrade to inexact instead
 * of throwing SecurityException.
 */
@Singleton
class AndroidReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scheduleRepository: ScheduleRepository,
    private val quietHoursStore: QuietHoursStore,
) : ReminderScheduler {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    override suspend fun rescheduleAll() {
        val now = LocalDateTime.now()
        val quietHours = quietHoursStore.observe().first()
        // Cancel the recurring alarms we know about first — disabled
        // schedules keep their rows, so their stale alarms must go. Snooze
        // one-shots are deliberately left alone: they are short-lived and
        // their fire handler ignores disabled/deleted schedules, so an app
        // restart must not silently drop a pending reminder.
        scheduleRepository.observeAllSchedules().first().forEach { cancelRecurringAlarm(it.id) }
        scheduleRepository.observeEnabledSchedules().first().forEach { armAlarm(it, now, quietHours) }
    }

    override suspend fun reschedule(scheduleId: Long) {
        val schedule = scheduleRepository.getSchedule(scheduleId)
        // State changed (edit/toggle/delete/logged): drop any snooze too.
        cancelAlarm(scheduleId)
        if (schedule != null && schedule.enabled) {
            armAlarm(schedule, LocalDateTime.now(), quietHoursStore.observe().first())
        }
    }

    override suspend fun onFeedLogged(scheduleId: Long?) {
        // Logging consumes the current occurrence; the next one is either
        // tomorrow's slot or (if logged early) still today's — recompute.
        if (scheduleId == null) rescheduleAll() else reschedule(scheduleId)
    }

    override suspend fun snooze(scheduleId: Long) {
        val triggerMillis = NextTriggerCalculator.snoozeTriggerMillis(
            now = LocalDateTime.now(),
            zone = ZoneId.systemDefault(),
        )
        val pendingIntent = snoozePendingIntentFor(scheduleId)
        alarmManager.cancel(pendingIntent)
        setWakeupAlarm(triggerMillis, pendingIntent)
    }

    private fun armAlarm(schedule: FeedingSchedule, now: LocalDateTime, quietHours: QuietHours) {
        // Quiet hours (T3.5): a schedule whose feeding time falls in the
        // window is never armed, so no reminder can fire inside it. The
        // caller has already cancelled any stale alarm; the next arming pass
        // (quiet-hours edit, app start, boot, worker) picks the schedule up
        // again once its time leaves the window. Feeding times are fixed
        // wall-clock values, so this suppresses every occurrence of the
        // schedule, DST included — the window is compared before any
        // instant resolution, exactly as NextTriggerCalculator rebuilds
        // occurrences from wall-clock parts.
        if (quietHours.contains(schedule.timeOfDay)) return
        val triggerMillis = NextTriggerCalculator.nextTriggerMillis(
            schedule = schedule,
            now = now,
            zone = ZoneId.systemDefault(),
        ) ?: return // Empty repeatDays: nothing to arm.
        val pendingIntent = pendingIntentFor(schedule.id)
        alarmManager.cancel(pendingIntent)
        setWakeupAlarm(triggerMillis, pendingIntent)
    }

    private fun setWakeupAlarm(triggerMillis: Long, pendingIntent: PendingIntent) {
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent,
            )
        } else {
            // Defensive degradation; T2.1's onboarding gate should have
            // kept the app out of this state.
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent,
            )
        }
    }

    private fun cancelAlarm(scheduleId: Long) {
        cancelRecurringAlarm(scheduleId)
        cancelSnoozeAlarm(scheduleId)
    }

    private fun cancelRecurringAlarm(scheduleId: Long) {
        alarmManager.cancel(pendingIntentFor(scheduleId))
    }

    private fun cancelSnoozeAlarm(scheduleId: Long) {
        alarmManager.cancel(snoozePendingIntentFor(scheduleId))
    }

    private fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        alarmManager.canScheduleExactAlarms()

    private fun pendingIntentFor(scheduleId: Long): PendingIntent {
        val intent = Intent(context, FeedingAlarmReceiver::class.java).apply {
            action = ACTION_FEEDING_ALARM_FIRED
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
        }
        return PendingIntent.getBroadcast(
            context,
            // Schedule ids are autoincrement row ids; the int range is ample
            // and keeps the alarm dump readable.
            scheduleId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * The snooze one-shot targets the same receiver but is a distinct
     * PendingIntent (own action + negative request code), so arming or
     * cancelling it never touches the occurrence alarm.
     */
    private fun snoozePendingIntentFor(scheduleId: Long): PendingIntent {
        val intent = Intent(context, FeedingAlarmReceiver::class.java).apply {
            action = ACTION_SNOOZE_FIRED
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
        }
        return PendingIntent.getBroadcast(
            context,
            (-scheduleId).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_FEEDING_ALARM_FIRED = "tz.co.izwebgroup.dogfeed.action.FEEDING_ALARM_FIRED"
        const val ACTION_SNOOZE_FIRED = "tz.co.izwebgroup.dogfeed.action.SNOOZE_FIRED"
        const val EXTRA_SCHEDULE_ID = "scheduleId"
    }
}
