package com.example.dogfeed.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalTime

@Entity(
    tableName = "feeding_schedules",
    foreignKeys = [
        // T3.4: deleting a pet removes its schedules (and, via feeding_logs, its logs).
        ForeignKey(
            entity = Pet::class,
            parentColumns = ["id"],
            childColumns = ["petId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("petId")],
)
data class FeedingSchedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val petId: Long,
    /** Wall-clock feeding time, stored as seconds since midnight (see DogFeedConverters). */
    val timeOfDay: LocalTime,
    /**
     * Day-of-week bitmask, bit 0 = Sunday ... bit 6 = Saturday, matching
     * SQLite's `strftime('%w')` so the next-feed query can test it directly.
     * Map from [java.time.DayOfWeek] with `value % 7` (Mon=1..Sun=7 mod 7).
     */
    val repeatDays: Int,
    val portionGrams: Int,
    val foodType: FoodType,
    val enabled: Boolean = true,
    /** Optional prep note from the editor's "Notes" field (mockup 02); null when blank. */
    val notes: String? = null,
)
