package tz.co.izwebgroup.dogfeed.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "feeding_logs",
    foreignKeys = [
        ForeignKey(
            entity = Pet::class,
            parentColumns = ["id"],
            childColumns = ["petId"],
            onDelete = ForeignKey.CASCADE,
        ),
        // Schedule deletion must not erase feeding history: the log survives with
        // scheduleId nulled out (pet + planned time still identify the event).
        ForeignKey(
            entity = FeedingSchedule::class,
            parentColumns = ["id"],
            childColumns = ["scheduleId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("petId"),
        Index("plannedAt"),
        Index("scheduleId"),
        // History screen's common filter: one pet, ordered by planned time.
        Index(value = ["petId", "plannedAt"]),
    ],
)
data class FeedingLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Originating schedule; null once the schedule is deleted (FK SET NULL). */
    val scheduleId: Long?,
    val petId: Long,
    /** Scheduled feeding instant, epoch millis. */
    val plannedAt: Long,
    /** When the feeding actually happened (or was logged), epoch millis; null until logged. */
    val actualAt: Long?,
    val status: FeedingStatus,
    val note: String?,
)
