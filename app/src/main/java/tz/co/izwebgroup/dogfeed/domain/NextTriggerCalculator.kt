package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Pure next-occurrence math for the alarm engine (T2.2).
 *
 * Occurrences are always rebuilt from wall-clock parts — a date plus the
 * schedule's [FeedingSchedule.timeOfDay] — never by adding fixed 86400 s
 * offsets to a previous instant. Converting the occurrence with
 * [java.time.ZonedDateTime] then handles DST correctly:
 *
 * - Spring-forward gap (02:30 doesn't exist): the pre-transition offset is
 *   used, so the alarm fires at the first instant after the gap (03:30 wall
 *   clock) instead of vanishing or firing an hour early.
 * - Fall-back overlap (01:30 happens twice): the earlier offset wins, so the
 *   alarm fires on the first pass, matching user expectation.
 */
object NextTriggerCalculator {

    /**
     * First occurrence strictly after [now] within the next 7 days, using the
     * day-of-week bit rule (bit 0 = Sunday ... bit 6 = Saturday, matching
     * SQLite's `strftime('%w')`). Null when [schedule.repeatDays] is empty.
     */
    fun nextOccurrenceAfter(
        schedule: FeedingSchedule,
        now: LocalDateTime,
    ): LocalDateTime? {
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

    /**
     * Epoch millis of the next occurrence in [zone]. DST-safe by construction:
     * the occurrence is resolved through [java.time.ZonedDateTime], not by
     * shifting a previous epoch.
     */
    fun nextTriggerMillis(
        schedule: FeedingSchedule,
        now: LocalDateTime,
        zone: ZoneId,
    ): Long? = nextOccurrenceAfter(schedule, now)
        ?.atZone(zone)
        ?.toInstant()
        ?.toEpochMilli()

    /**
     * Occurrences on the days from [windowDays] days before [now]'s date
     * through [now]'s date that fall strictly before [now], newest first,
     * using the same day-of-week bit rule as [nextOccurrenceAfter]. Backing
     * store for missed-feed detection (T2.4): wall-clock parts are rebuilt
     * per date, so DST transitions shift nothing — conversion to an instant
     * stays the caller's job via [java.time.ZonedDateTime], exactly as for
     * forward-looking occurrences.
     */
    fun pastOccurrencesBefore(
        schedule: FeedingSchedule,
        now: LocalDateTime,
        windowDays: Int = 7,
    ): List<LocalDateTime> {
        val occurrences = mutableListOf<LocalDateTime>()
        for (offset in 0..windowDays.toLong()) {
            val date = now.toLocalDate().minusDays(offset.toLong())
            val bit = date.dayOfWeek.value % 7
            if ((schedule.repeatDays shr bit) and 1 == 1) {
                val candidate = date.atTime(schedule.timeOfDay)
                if (candidate.isBefore(now)) occurrences += candidate
            }
        }
        return occurrences
    }

    /**
     * Epoch millis [minutes] after [now], resolved through [zone] — the
     * snooze one-shot (T2.3). Wall-clock addition, so a snooze straddling a
     * DST transition lands on the correctly shifted instant instead of
     * drifting with a fixed duration.
     */
    fun snoozeTriggerMillis(
        now: LocalDateTime,
        zone: ZoneId,
        minutes: Long = 15,
    ): Long = now.plusMinutes(minutes).atZone(zone).toInstant().toEpochMilli()
}
