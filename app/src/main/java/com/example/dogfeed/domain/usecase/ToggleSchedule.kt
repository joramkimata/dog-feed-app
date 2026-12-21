package com.example.dogfeed.domain.usecase

import com.example.dogfeed.data.repository.ScheduleRepository
import com.example.dogfeed.domain.ReminderScheduler
import javax.inject.Inject

/**
 * Enables/disables a schedule (Home quick toggle, editor switch) and asks the
 * reminder engine to re-arm — the no-op binding keeps this harmless until T2.2.
 */
class ToggleSchedule @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
    private val reminderScheduler: ReminderScheduler,
) {
    suspend operator fun invoke(scheduleId: Long, enabled: Boolean) {
        scheduleRepository.setEnabled(scheduleId, enabled)
        reminderScheduler.reschedule(scheduleId)
    }
}
