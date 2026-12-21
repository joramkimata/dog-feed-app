package com.example.dogfeed.domain

/**
 * Seam between the data/use-case layer and the alarm engine. Use cases call
 * this after mutating schedules or writing logs; implemented by
 * AndroidReminderScheduler (T2.2), bound in SchedulerModule.
 */
interface ReminderScheduler {
    /** Re-arm alarms for every enabled schedule (boot, package replaced, bulk edits). */
    suspend fun rescheduleAll()

    /** Re-arm the alarm for one schedule after create/edit/toggle/delete. */
    suspend fun reschedule(scheduleId: Long)

    /** A feeding was just logged; cancel or shift the schedule's pending alarm. */
    suspend fun onFeedLogged(scheduleId: Long?)
}


