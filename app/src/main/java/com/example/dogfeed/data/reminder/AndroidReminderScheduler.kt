package com.example.dogfeed.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.dogfeed.data.local.entity.FeedingSchedule
import com.example.dogfeed.data.repository.ScheduleRepository
import com.example.dogfeed.domain.NextTriggerCalculator
import com.example.dogfeed.domain.ReminderScheduler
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
) : ReminderScheduler {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    override suspend fun rescheduleAll() {
        val now = LocalDateTime.now()
        // Cancel everything we know about first — disabled schedules keep
        // their rows, so their stale alarms must go. Alarms of schedules
        // deleted since the last arm are handled defensively by
        // [FeedingAlarmReceiver] (unknown id -> no-op).
        scheduleRepository.observeAllSchedules().first().forEach { cancelAlarm(it.id) }
        scheduleRepository.observeEnabledSchedules().first().forEach { armAlarm(it, now) }
    }

    override suspend fun reschedule(scheduleId: Long) {
        val schedule = scheduleRepository.getSchedule(scheduleId)
        cancelAlarm(scheduleId)
        if (schedule != null && schedule.enabled) {
            armAlarm(schedule, LocalDateTime.now())
        }
    }

    override suspend fun onFeedLogged(scheduleId: Long?) {
        // Logging consumes the current occurrence; the next one is either
        // tomorrow's slot or (if logged early) still today's — recompute.
        if (scheduleId == null) rescheduleAll() else reschedule(scheduleId)
    }

    private fun armAlarm(schedule: FeedingSchedule, now: LocalDateTime) {
        val triggerMillis = NextTriggerCalculator.nextTriggerMillis(
            schedule = schedule,
            now = now,
            zone = ZoneId.systemDefault(),
        ) ?: return // Empty repeatDays: nothing to arm.
        val pendingIntent = pendingIntentFor(schedule.id)
        alarmManager.cancel(pendingIntent)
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
        alarmManager.cancel(pendingIntentFor(scheduleId))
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

    companion object {
        const val ACTION_FEEDING_ALARM_FIRED = "com.example.dogfeed.action.FEEDING_ALARM_FIRED"
        const val EXTRA_SCHEDULE_ID = "scheduleId"
    }
}
