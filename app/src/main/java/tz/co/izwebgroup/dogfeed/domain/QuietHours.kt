package tz.co.izwebgroup.dogfeed.domain

import java.time.LocalTime

/**
 * Quiet hours: a daily wall-clock window during which DogFeed neither
 * reminds nor marks feedings missed (T3.5).
 *
 * Quiet hours are wall-clock only, like feeding times, so DST transitions
 * shift nothing: the window is compared against a schedule's
 * `timeOfDay` before any instant resolution — the same rule
 * [NextTriggerCalculator] applies when it rebuilds occurrences from
 * wall-clock parts.
 */
data class QuietHours(
    val enabled: Boolean,
    val start: LocalTime,
    val end: LocalTime,
) {
    /**
     * True when [time] falls in the window. The window is half-open
     * `[start, end)`: a feeding exactly at [start] is quiet, one exactly at
     * [end] is not. When [start] is after [end] the window wraps midnight
     * (22:00–06:00). When [start] equals [end] the window is empty and
     * contains nothing, so a degenerate pick can never silence the whole day.
     */
    fun contains(time: LocalTime): Boolean {
        if (!enabled) return false
        return if (start.isAfter(end)) {
            !time.isBefore(start) || time.isBefore(end)
        } else {
            !time.isBefore(start) && time.isBefore(end)
        }
    }

    companion object {
        /**
         * The staged default: quiet hours off, with a typical night window
         * ready for the moment the user switches them on.
         */
        val DEFAULT = QuietHours(
            enabled = false,
            start = LocalTime.of(22, 0),
            end = LocalTime.of(6, 0),
        )
    }
}
