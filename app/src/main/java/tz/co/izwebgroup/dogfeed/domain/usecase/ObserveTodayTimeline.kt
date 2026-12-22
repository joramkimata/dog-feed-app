package tz.co.izwebgroup.dogfeed.domain.usecase

import tz.co.izwebgroup.dogfeed.data.local.dao.TimelineEntry
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.data.repository.PetRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.model.TimelineItem
import tz.co.izwebgroup.dogfeed.domain.model.TimelineStatus
import tz.co.izwebgroup.dogfeed.domain.model.toTimelineStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * Home "Today" timeline (mockup 01): today's stored logs merged with today's
 * enabled schedule occurrences. A scheduled feeding with no log yet shows as a
 * derived UPCOMING row; the T2.4 reconcile worker later turns past-due
 * unlogged feedings into MISSED logs, at which point they flow through the
 * stored-log path instead.
 */
class ObserveTodayTimeline @Inject constructor(
    private val logRepository: LogRepository,
    private val scheduleRepository: ScheduleRepository,
    private val petRepository: PetRepository,
) {
    operator fun invoke(today: LocalDate = LocalDate.now()): Flow<List<TimelineItem>> =
        combine(
            logRepository.observeTimeline(today),
            scheduleRepository.observeAllSchedules(),
            petRepository.observePets(),
        ) { entries, schedules, pets ->
            val petNames = pets.associate { it.id to it.name }
            buildTodayTimeline(entries, schedules, today, petNames)
        }

    companion object {
        /**
         * Pure merge, exposed for unit tests. [petNames] fills the name on
         * derived UPCOMING rows (schedules carry no name); stored-log rows get
         * theirs from the join.
         */
        fun buildTodayTimeline(
            entries: List<TimelineEntry>,
            schedules: List<FeedingSchedule>,
            today: LocalDate,
            petNames: Map<Long, String> = emptyMap(),
        ): List<TimelineItem> {
            val todayBit = 1 shl (today.dayOfWeek.value % 7)
            val occurrences = schedules.filter {
                it.enabled && (it.repeatDays and todayBit) != 0
            }
            val occurrenceIds = occurrences.mapTo(mutableSetOf()) { it.id }
            val logsByScheduleId = entries
                .mapNotNull { entry -> entry.log.scheduleId?.let { it to entry } }
                .groupBy({ it.first }, { it.second })

            val items = mutableListOf<TimelineItem>()
            occurrences.forEach { schedule ->
                val logs = logsByScheduleId[schedule.id].orEmpty()
                if (logs.isEmpty()) {
                    items += schedule.toUpcomingItem(today, petNames)
                } else {
                    logs.forEach { items += it.toTimelineItem() }
                }
            }
            // Logs whose schedule is gone, disabled today, or on another weekday
            // (deleted schedule, ad-hoc log) still belong to the timeline.
            entries.filterNot { entry ->
                entry.log.scheduleId != null && entry.log.scheduleId in occurrenceIds
            }.forEach { items += it.toTimelineItem() }

            return items.sortedBy { it.plannedAtMillis }
        }

        private fun FeedingSchedule.toUpcomingItem(
            today: LocalDate,
            petNames: Map<Long, String>,
        ) = TimelineItem(
            plannedAtMillis = ZonedDateTime
                .of(today, timeOfDay, ZoneId.systemDefault())
                .toInstant().toEpochMilli(),
            petId = petId,
            petName = petNames[petId].orEmpty(),
            petPhotoUri = null,
            portionGrams = portionGrams,
            foodType = foodType,
            status = TimelineStatus.UPCOMING,
            logId = null,
            scheduleId = id,
            note = null,
        )

        private fun TimelineEntry.toTimelineItem() = TimelineItem(
            plannedAtMillis = log.plannedAt,
            petId = log.petId,
            petName = petName,
            petPhotoUri = petPhotoUri,
            portionGrams = schedulePortionGrams,
            foodType = scheduleFoodType,
            status = log.status.toTimelineStatus(),
            logId = log.id,
            scheduleId = log.scheduleId,
            note = log.note,
        )
    }
}
