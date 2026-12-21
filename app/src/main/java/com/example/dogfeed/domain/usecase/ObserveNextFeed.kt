package com.example.dogfeed.domain.usecase

import com.example.dogfeed.data.local.entity.FeedingSchedule
import com.example.dogfeed.data.repository.PetRepository
import com.example.dogfeed.data.repository.ScheduleRepository
import com.example.dogfeed.domain.NextTriggerCalculator
import com.example.dogfeed.domain.model.NextFeed
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

/**
 * Resolves the next scheduled feeding for the Home hero card (mockup 01):
 * the DAO picks the winning schedule (day-of-week aware), and this use case
 * derives the exact upcoming occurrence with the same rule, then attaches the
 * pet. T3.1 drives refreshes (<=30s) for the ticking countdown.
 */
class ObserveNextFeed @Inject constructor(
    private val scheduleRepository: ScheduleRepository,
    private val petRepository: PetRepository,
) {
    suspend operator fun invoke(now: LocalDateTime = LocalDateTime.now()): NextFeed? {
        val nowEpochSec = now.atZone(ZoneId.systemDefault()).toEpochSecond()
        val schedule = scheduleRepository.getNextFeed(nowEpochSec) ?: return null
        val nextAt = nextOccurrenceAfter(schedule, now) ?: return null
        return NextFeed(
            schedule = schedule,
            pet = petRepository.getPet(schedule.petId),
            nextAt = nextAt,
        )
    }

    companion object {
        /**
         * First occurrence strictly after [now] within the next 7 days. The
         * rule lives in [NextTriggerCalculator] (T2.2 extracted it so the
         * alarm engine and this display path share one implementation);
         * kept here for the Home hero card and its tests.
         */
        fun nextOccurrenceAfter(schedule: FeedingSchedule, now: LocalDateTime): LocalDateTime? =
            NextTriggerCalculator.nextOccurrenceAfter(schedule, now)
    }
}
