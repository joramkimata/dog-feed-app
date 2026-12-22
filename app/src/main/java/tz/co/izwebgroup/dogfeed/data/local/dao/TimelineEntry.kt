package tz.co.izwebgroup.dogfeed.data.local.dao

import androidx.room.Embedded
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import java.time.LocalTime

/**
 * A feeding log joined with the pet it belongs to and (when it still exists)
 * the schedule that produced it. Schedule fields are null for logs whose
 * schedule was deleted (FK SET NULL keeps the history row).
 */
data class TimelineEntry(
    @Embedded(prefix = "log_") val log: FeedingLog,
    val petName: String,
    val petPhotoUri: String?,
    val scheduleTimeOfDay: LocalTime?,
    val schedulePortionGrams: Int?,
    val scheduleFoodType: FoodType?,
)

/** Convenience views over [TimelineEntry.log] for UI-layer mapping. */
val TimelineEntry.status: FeedingStatus get() = log.status
