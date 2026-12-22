package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Feeding-streak math for the Home streak card (mockup 01: "fed on time every
 * day"). Pure function over stored logs so it is testable without a device.
 *
 * Rules (product decisions, documented here because the mockups don't specify):
 * - A day counts toward the streak only if it has at least one log and EVERY
 *   log that day is FED. SKIPPED, LATE, and MISSED each break the streak.
 * - The walk starts at [today]; if today has no logs yet the day is simply not
 *   finished, so it neither extends nor breaks the streak (the count may run
 *   through yesterday).
 * - Any day with no logs at all stops the walk — the streak means consecutive
 *   days, and a gap (unlogged or pre-install) ends it.
 */
object StreakCalculator {
    fun computeStreak(logs: List<FeedingLog>, today: LocalDate): Int {
        if (logs.isEmpty()) return 0
        val zone = ZoneId.systemDefault()
        val logsByDay = logs.groupBy {
            Instant.ofEpochMilli(it.plannedAt).atZone(zone).toLocalDate()
        }
        var cursor = if (logsByDay.containsKey(today)) today else today.minusDays(1)
        var streak = 0
        while (true) {
            val dayLogs = logsByDay[cursor] ?: break
            if (dayLogs.all { it.status == FeedingStatus.FED }) {
                streak++
                cursor = cursor.minusDays(1)
            } else {
                break
            }
        }
        return streak
    }
}
