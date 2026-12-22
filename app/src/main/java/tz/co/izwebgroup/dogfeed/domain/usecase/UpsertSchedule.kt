package tz.co.izwebgroup.dogfeed.domain.usecase

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.ReminderScheduler
import javax.inject.Inject

/**
 * Creates or updates a schedule (editor save, mockup 02) and triggers the
 * alarm reschedule the plan hangs off this use case — real alarm math lands
 * in T2.2 behind [ReminderScheduler].
 *
 * This use case owns [FeedingSchedule.createdAt] (TASK-14): inserts are
 * stamped with [nowMillis] and updates always carry the stored row's value,
 * because callers (the editor) rebuild the entity from form state and cannot
 * be expected to thread the column through. Without this, the MISSED
 * reconcile guard would see a fresh `createdAt` on every edit — or, worse,
 * the 0 default wiping a real stamp.
 */
class UpsertSchedule @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(
        schedule: FeedingSchedule,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long {
        val toWrite = if (schedule.id == 0L) {
            schedule.copy(createdAt = nowMillis)
        } else {
            val existing = scheduleRepository.getSchedule(schedule.id)
            if (existing == null) schedule else schedule.copy(createdAt = existing.createdAt)
        }
        val scheduleId = scheduleRepository.upsertSchedule(toWrite)
        reminderScheduler.reschedule(scheduleId)
        return scheduleId
    }
}
