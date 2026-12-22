package tz.co.izwebgroup.dogfeed.domain.model

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType

/**
 * Display status for one timeline row. Mirrors the stored [FeedingStatus] values
 * plus UPCOMING, which is never stored: it is derived for today's scheduled
 * feedings that have no log yet (the T2.4 worker later turns past-due unlogged
 * feedings into MISSED logs).
 */
enum class TimelineStatus {
    FED,
    SKIPPED,
    LATE,
    MISSED,
    UPCOMING,
}

fun FeedingStatus.toTimelineStatus(): TimelineStatus = TimelineStatus.valueOf(name)

/**
 * One row of the Home "Today" timeline (mockup 01): either a stored log or a
 * derived upcoming feeding. [logId] is null for derived rows; [note] is null
 * for derived rows and for rows whose schedule was deleted.
 */
data class TimelineItem(
    val plannedAtMillis: Long,
    val petId: Long,
    val petName: String,
    val petPhotoUri: String?,
    val portionGrams: Int?,
    val foodType: FoodType?,
    val status: TimelineStatus,
    val logId: Long?,
    val scheduleId: Long?,
    val note: String?,
)
