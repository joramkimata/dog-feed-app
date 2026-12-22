package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus

/**
 * On-time ratio for the History weekly summary card (mockup 03). Pure function,
 * tested in T1.2 and consumed by the T3.3 screen.
 *
 * Denominator: decided feedings — FED + LATE + MISSED. Intentional SKIPPED
 * feedings are excluded on both sides: a deliberate skip is neither an on-time
 * success nor a failure. Returns null when there is nothing decided (the card
 * shows an empty state instead of a misleading 0% or NaN).
 */
object OnTimeCalculator {
    fun onTimeRatio(logs: List<FeedingLog>): Double? {
        val decided = logs.count { it.status != FeedingStatus.SKIPPED }
        if (decided == 0) return null
        val onTime = logs.count { it.status == FeedingStatus.FED }
        return onTime.toDouble() / decided
    }
}
