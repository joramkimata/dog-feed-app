package tz.co.izwebgroup.dogfeed.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM feeding_schedules WHERE petId = :petId ORDER BY timeOfDay ASC")
    fun observeForPet(petId: Long): Flow<List<FeedingSchedule>>

    @Query("SELECT * FROM feeding_schedules ORDER BY timeOfDay ASC")
    fun observeAll(): Flow<List<FeedingSchedule>>

    @Query("SELECT * FROM feeding_schedules WHERE id = :scheduleId")
    suspend fun getById(scheduleId: Long): FeedingSchedule?

    @Query("SELECT * FROM feeding_schedules WHERE enabled = 1 ORDER BY timeOfDay ASC")
    fun observeEnabled(): Flow<List<FeedingSchedule>>

    @Insert
    suspend fun insert(schedule: FeedingSchedule): Long

    @Update
    suspend fun update(schedule: FeedingSchedule)

    @Query("UPDATE feeding_schedules SET enabled = :enabled WHERE id = :scheduleId")
    suspend fun setEnabled(scheduleId: Long, enabled: Boolean)

    @Delete
    suspend fun delete(schedule: FeedingSchedule)

    /**
     * Next scheduled feeding at or after [nowEpochSec] (epoch seconds), day-of-week
     * aware: scans today plus the next 6 days and picks the earliest enabled
     * occurrence whose repeatDays bit (bit 0 = Sunday ... bit 6 = Saturday, matching
     * `strftime('%w')`) is set and whose timeOfDay is still ahead of now.
     *
     * Candidate instants are approximated as n days * 86400s from local midnight;
     * wall-clock semantics hold except across DST transitions, which T2.2's
     * scheduler recomputes properly. Returns null when no enabled schedule fires
     * within the next week (impossible with a non-empty repeatDays, but kept honest).
     */
    @Query(
        """
        WITH RECURSIVE day_offsets(n, weekday, now_second_of_day) AS (
            SELECT
                0,
                CAST(strftime('%w', :nowEpochSec, 'unixepoch', 'localtime') AS INTEGER),
                CAST(strftime('%H', :nowEpochSec, 'unixepoch', 'localtime') AS INTEGER) * 3600
                    + CAST(strftime('%M', :nowEpochSec, 'unixepoch', 'localtime') AS INTEGER) * 60
                    + CAST(strftime('%S', :nowEpochSec, 'unixepoch', 'localtime') AS INTEGER)
            UNION ALL
            SELECT n + 1, (weekday + 1) % 7, now_second_of_day
            FROM day_offsets WHERE n < 6
        )
        SELECT schedule.* FROM day_offsets d
        JOIN feeding_schedules schedule
            ON schedule.enabled = 1
            AND ((schedule.repeatDays >> d.weekday) & 1) = 1
        WHERE d.n * 86400 + schedule.timeOfDay > d.now_second_of_day
        ORDER BY d.n * 86400 + schedule.timeOfDay ASC
        LIMIT 1
        """
    )
    fun observeNextFeed(nowEpochSec: Long): Flow<FeedingSchedule?>
}
