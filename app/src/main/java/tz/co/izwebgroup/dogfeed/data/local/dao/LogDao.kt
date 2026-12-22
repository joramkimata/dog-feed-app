package tz.co.izwebgroup.dogfeed.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {
    /**
     * Today's timeline: logs whose planned time falls in [dayStartMillis, dayEndMillis)
     * (epoch millis, local-day boundaries), joined with pet and originating schedule,
     * ordered by planned time.
     */
    @Query(
        """
        SELECT log.id AS log_id,
               log.scheduleId AS log_scheduleId,
               log.petId AS log_petId,
               log.plannedAt AS log_plannedAt,
               log.actualAt AS log_actualAt,
               log.status AS log_status,
               log.note AS log_note,
               pet.name AS petName,
               pet.photoUri AS petPhotoUri,
               schedule.timeOfDay AS scheduleTimeOfDay,
               schedule.portionGrams AS schedulePortionGrams,
               schedule.foodType AS scheduleFoodType
        FROM feeding_logs log
        JOIN pets pet ON pet.id = log.petId
        LEFT JOIN feeding_schedules schedule ON schedule.id = log.scheduleId
        WHERE log.plannedAt >= :dayStartMillis AND log.plannedAt < :dayEndMillis
        ORDER BY log.plannedAt ASC, log.id ASC
        """
    )
    fun observeTimeline(dayStartMillis: Long, dayEndMillis: Long): Flow<List<TimelineEntry>>

    /**
     * Feeding history, newest first, paged. Null [petId], [fromMillis], or [toMillis]
     * mean "no filter" on that axis; [toMillis] is exclusive.
     */
    @Query(
        """
        SELECT * FROM feeding_logs
        WHERE (:petId IS NULL OR petId = :petId)
            AND (:fromMillis IS NULL OR plannedAt >= :fromMillis)
            AND (:toMillis IS NULL OR plannedAt < :toMillis)
        ORDER BY plannedAt DESC, id DESC
        """
    )
    fun observeHistory(
        petId: Long?,
        fromMillis: Long?,
        toMillis: Long?,
    ): PagingSource<Int, FeedingLog>

    @Insert
    suspend fun insert(log: FeedingLog): Long

    @Update
    suspend fun update(log: FeedingLog)

    @Query(
        """
        UPDATE feeding_logs
        SET status = :status, actualAt = :actualAtMillis
        WHERE id = :logId
        """
    )
    suspend fun markLogged(logId: Long, status: FeedingStatus, actualAtMillis: Long?)

    @Query("SELECT COUNT(*) FROM feeding_logs WHERE petId = :petId")
    suspend fun countForPet(petId: Long): Int

    /** All logs from [fromMillis] (epoch millis, inclusive), optionally for one pet. */
    @Query(
        """
        SELECT * FROM feeding_logs
        WHERE plannedAt >= :fromMillis AND (:petId IS NULL OR petId = :petId)
        ORDER BY plannedAt ASC
        """
    )
    suspend fun getLogsSince(fromMillis: Long, petId: Long?): List<FeedingLog>

    /**
     * The log tied to one schedule occurrence, if any — lets the reconcile
     * pass (T2.4) skip occurrences that already have a row, and lets
     * [tz.co.izwebgroup.dogfeed.domain.usecase.LogFeed] consume a MISSED row
     * instead of inserting a duplicate when the feeding is logged late.
     */
    @Query(
        """
        SELECT * FROM feeding_logs
        WHERE scheduleId = :scheduleId AND plannedAt = :plannedAt
        ORDER BY id ASC LIMIT 1
        """
    )
    suspend fun getLogForOccurrence(scheduleId: Long, plannedAt: Long): FeedingLog?
}
