package tz.co.izwebgroup.dogfeed.ui.history

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.notifications.ReminderTexts
import tz.co.izwebgroup.dogfeed.domain.OnTimeCalculator
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Resolved pet/schedule references a paged [FeedingLog] needs to render a row:
 * the history PagingSource returns bare logs, while the mockup rows show the
 * pet name and the scheduled portion. A log whose schedule was deleted keeps
 * its row (FK SET NULL) and simply loses the portion.
 */
data class HistoryLookup(
    val petsById: Map<Long, Pet> = emptyMap(),
    val schedulesById: Map<Long, FeedingSchedule> = emptyMap(),
)

/** One day of history rows under a "Today" / "Yesterday" / date header. */
data class HistoryDayGroup(val label: String, val rows: List<FeedingLog>)

/** Fully resolved display model for one history row (mockup 03). */
data class HistoryRowModel(
    val time: String,
    val title: String,
    val subtitle: String,
    val status: HistoryRowStatus,
)

enum class HistoryRowStatus { FED, SKIPPED, LATE, MISSED }

object HistoryGrouper {
    // The app's strings are all English, so date labels are pinned to English
    // too (and the tests stay locale-independent).
    private val headerFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH)
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun dayOf(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()

    fun timeOf(epochMillis: Long): LocalTime =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalTime()

    fun timeLabel(epochMillis: Long): String = timeOf(epochMillis).format(timeFormatter)

    /**
     * Groups [logs] by planned local date, newest day first; within a day the
     * rows are chronological (the mockup lists a day top-to-bottom), even
     * though the PagingSource delivers newest-first.
     */
    fun group(logs: List<FeedingLog>, today: LocalDate): List<HistoryDayGroup> =
        logs.groupBy { dayOf(it.plannedAt) }
            .entries
            .sortedByDescending { it.key }
            .map { (day, dayLogs) ->
                HistoryDayGroup(
                    label = when (day) {
                        today -> "Today"
                        today.minusDays(1) -> "Yesterday"
                        else -> day.format(headerFormatter)
                    },
                    rows = dayLogs.sortedBy { it.plannedAt },
                )
            }
}

object HistoryRows {
    fun build(log: FeedingLog, lookup: HistoryLookup): HistoryRowModel {
        val schedule = log.scheduleId?.let { lookup.schedulesById[it] }
        val petName = lookup.petsById[log.petId]?.name
        val isTreat = schedule?.foodType == FoodType.TREATS
        val title = when {
            isTreat -> "Treat"
            else -> ReminderTexts.mealLabel(HistoryGrouper.timeOf(log.plannedAt))
        }
        val portion = when {
            isTreat -> "1 treat"
            schedule != null -> "${schedule.portionGrams} g"
            else -> null
        }
        return HistoryRowModel(
            time = HistoryGrouper.timeLabel(log.plannedAt),
            title = title,
            subtitle = listOfNotNull(petName, portion).joinToString(" · "),
            status = when (log.status) {
                FeedingStatus.FED -> HistoryRowStatus.FED
                FeedingStatus.SKIPPED -> HistoryRowStatus.SKIPPED
                FeedingStatus.LATE -> HistoryRowStatus.LATE
                FeedingStatus.MISSED -> HistoryRowStatus.MISSED
            },
        )
    }
}

data class PerPetOnTime(val petName: String, val onTime: Int, val decided: Int)

/**
 * This week's feeding outcomes for the summary card (mockup 03). "Decided"
 * means FED + LATE + MISSED — a deliberate SKIPPED is neither an on-time
 * success nor a failure, matching [OnTimeCalculator]. [dailyBuckets] counts
 * decided feedings per day, Monday first, seven entries.
 */
data class WeeklySummary(
    val onTime: Int,
    val decided: Int,
    val ratio: Double?,
    val perPet: List<PerPetOnTime>,
    val dailyBuckets: List<Int>,
    val weekStart: LocalDate,
)

object HistorySummarizer {
    fun summarize(weekLogs: List<FeedingLog>, pets: List<Pet>, today: LocalDate): WeeklySummary {
        val weekStart = today.with(DayOfWeek.MONDAY)
        val weekEnd = weekStart.plusDays(6)
        val inWeek = weekLogs.filter {
            val day = HistoryGrouper.dayOf(it.plannedAt)
            day >= weekStart && day <= weekEnd
        }
        val decided = inWeek.filter { it.status != FeedingStatus.SKIPPED }
        return WeeklySummary(
            onTime = decided.count { it.status == FeedingStatus.FED },
            decided = decided.size,
            ratio = OnTimeCalculator.onTimeRatio(inWeek),
            perPet = pets.mapNotNull { pet ->
                val petDecided = decided.filter { it.petId == pet.id }
                if (petDecided.isEmpty()) {
                    null
                } else {
                    PerPetOnTime(
                        petName = pet.name,
                        onTime = petDecided.count { it.status == FeedingStatus.FED },
                        decided = petDecided.size,
                    )
                }
            },
            dailyBuckets = (0L..6L).map { offset ->
                val day = weekStart.plusDays(offset)
                decided.count { HistoryGrouper.dayOf(it.plannedAt) == day }
            },
            weekStart = weekStart,
        )
    }
}
