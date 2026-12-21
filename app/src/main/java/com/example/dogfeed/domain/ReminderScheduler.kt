package com.example.dogfeed.domain

import javax.inject.Inject

/**
 * Seam between the data/use-case layer and the Phase 2 alarm engine (T2.2).
 * Use cases call this after mutating schedules or writing logs; T2.2 replaces
 * [NoOpReminderScheduler]'s Hilt binding with the real exact-alarm scheduler.
 */
interface ReminderScheduler {
    /** Re-arm alarms for every enabled schedule (boot, package replaced, bulk edits). */
    suspend fun rescheduleAll()

    /** Re-arm the alarm for one schedule after create/edit/toggle/delete. */
    suspend fun reschedule(scheduleId: Long)

    /** A feeding was just logged; cancel or shift the schedule's pending alarm. */
    suspend fun onFeedLogged(scheduleId: Long?)
}

/** Placeholder until T2.2: keeps the use cases compilable and testable. */
class NoOpReminderScheduler @Inject constructor() : ReminderScheduler {
    override suspend fun rescheduleAll() = Unit
    override suspend fun reschedule(scheduleId: Long) = Unit
    override suspend fun onFeedLogged(scheduleId: Long?) = Unit
}
