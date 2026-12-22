package tz.co.izwebgroup.dogfeed.data.seed

import tz.co.izwebgroup.dogfeed.BuildConfig
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.data.repository.PetRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fills a fresh debug install with the mockup demo data — Bella and Max, their
 * feeding schedules, and a week of logs with mixed statuses — so the Phase 3
 * screens render populated without manual data entry.
 *
 * Debug builds only (guarded twice: the caller in [tz.co.izwebgroup.dogfeed.DogFeedApplication]
 * and here) and only when the database has no pets, so relaunching never
 * duplicates rows and never clobbers real user data.
 */
@Singleton
class SeedDataSource @Inject constructor(
    private val petRepository: PetRepository,
    private val scheduleRepository: ScheduleRepository,
    private val logRepository: LogRepository,
) {
    suspend fun seedIfEmpty(now: LocalDateTime = LocalDateTime.now()) {
        if (!BuildConfig.DEBUG) return
        if (petRepository.observePets().first().isNotEmpty()) return

        val bella = petRepository.upsertPet(
            Pet(name = "Bella", photoUri = null, notes = "Golden Retriever · 3 yrs · 28 kg"),
        )
        val max = petRepository.upsertPet(
            Pet(name = "Max", photoUri = null, notes = "Beagle · 5 yrs · 14 kg"),
        )

        val bellaBreakfast = addSchedule(bella, LocalTime.of(7, 30), 180, FoodType.DRY)
        val bellaLunch = addSchedule(bella, LocalTime.of(12, 30), 120, FoodType.DRY)
        val bellaDinner = addSchedule(bella, LocalTime.of(18, 0), 200, FoodType.WET)
        val maxBreakfast = addSchedule(max, LocalTime.of(8, 0), 100, FoodType.DRY)
        val maxDinner = addSchedule(max, LocalTime.of(18, 10), 150, FoodType.RAW)

        // One week of history plus today's feedings whose time has passed;
        // future occurrences stay unlogged so screens derive them as UPCOMING.
        val slots = listOf(
            Slot(bella, bellaBreakfast, LocalTime.of(7, 30)),
            Slot(bella, bellaLunch, LocalTime.of(12, 30)),
            Slot(bella, bellaDinner, LocalTime.of(18, 0)),
            Slot(max, maxBreakfast, LocalTime.of(8, 0)),
            Slot(max, maxDinner, LocalTime.of(18, 10)),
        )
        val today = now.toLocalDate()
        for (dayOffset in 7L downTo 0L) {
            for (slot in slots) {
                val planned = today.minusDays(dayOffset).atTime(slot.time)
                if (planned.isAfter(now)) continue
                val status = statusFor(slot, dayOffset)
                val plannedMillis =
                    planned.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val actualAt = when (status) {
                    FeedingStatus.FED -> plannedMillis + 2 * 60_000
                    FeedingStatus.LATE -> plannedMillis + 35 * 60_000
                    // Skipped and missed feedings never happened.
                    FeedingStatus.SKIPPED, FeedingStatus.MISSED -> null
                }
                logRepository.insertLog(
                    FeedingLog(
                        scheduleId = slot.scheduleId,
                        petId = slot.petId,
                        plannedAt = plannedMillis,
                        actualAt = actualAt,
                        status = status,
                        note = null,
                    ),
                )
            }
        }
    }

    private suspend fun addSchedule(
        petId: Long,
        time: LocalTime,
        portionGrams: Int,
        foodType: FoodType,
    ): Long = scheduleRepository.upsertSchedule(
        FeedingSchedule(
            petId = petId,
            timeOfDay = time,
            repeatDays = EVERY_DAY,
            portionGrams = portionGrams,
            foodType = foodType,
            enabled = true,
        ),
    )

    /**
     * Mostly FED (the "on time every day" home screen), with the mockup's
     * exceptions: Bella's lunch is usually skipped, one late dinner, one
     * missed dinner, so every status pill has data to render.
     */
    private fun statusFor(slot: Slot, dayOffset: Long): FeedingStatus = when {
        slot.time == LocalTime.of(12, 30) && dayOffset != 6L && dayOffset != 2L ->
            FeedingStatus.SKIPPED

        slot.time == LocalTime.of(18, 0) && dayOffset == 3L -> FeedingStatus.LATE
        slot.time == LocalTime.of(18, 10) && dayOffset == 4L -> FeedingStatus.MISSED
        else -> FeedingStatus.FED
    }

    private data class Slot(val petId: Long, val scheduleId: Long, val time: LocalTime)

    private companion object {
        /** All seven weekday bits (bit 0 = Sunday ... bit 6 = Saturday). */
        const val EVERY_DAY: Int = 0x7F
    }
}
