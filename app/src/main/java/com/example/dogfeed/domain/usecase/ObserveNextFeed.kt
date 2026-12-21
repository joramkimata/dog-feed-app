package com.example.dogfeed.domain.usecase

import com.example.dogfeed.data.local.entity.FeedingSchedule
import com.example.dogfeed.data.repository.PetRepository
import com.example.dogfeed.data.repository.ScheduleRepository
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
         * First occurrence strictly after [now] within the next 7 days, using
         * the same bit rule as the DAO query (bit 0 = Sunday ... bit 6 =
         * Saturday). Wall-clock semantics; DST recompute is T2.2's job.
         */
        fun nextOccurrenceAfter(schedule: FeedingSchedule, now: LocalDateTime): LocalDateTime? {
            for (offset in 0..6) {
                val date = now.toLocalDate().plusDays(offset.toLong())
                val bit = date.dayOfWeek.value % 7
                if ((schedule.repeatDays shr bit) and 1 == 1) {
                    val candidate = date.atTime(schedule.timeOfDay)
                    if (candidate.isAfter(now)) return candidate
                }
            }
            return null
        }
    }
}
