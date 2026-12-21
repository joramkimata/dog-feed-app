package com.example.dogfeed.domain.usecase

import com.example.dogfeed.data.local.entity.FeedingSchedule
import com.example.dogfeed.data.repository.ScheduleRepository
import com.example.dogfeed.domain.ReminderScheduler
import javax.inject.Inject

/**
 * Creates or updates a schedule (editor save, mockup 02) and triggers the
 * alarm reschedule the plan hangs off this use case — real alarm math lands
 * in T2.2 behind [ReminderScheduler].
 */
class UpsertSchedule @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(schedule: FeedingSchedule): Long {
        val scheduleId = scheduleRepository.upsertSchedule(schedule)
        reminderScheduler.reschedule(scheduleId)
        return scheduleId
    }
}
