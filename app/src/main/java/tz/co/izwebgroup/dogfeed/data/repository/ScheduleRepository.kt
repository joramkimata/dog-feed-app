package tz.co.izwebgroup.dogfeed.data.repository

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import kotlinx.coroutines.flow.Flow

interface ScheduleRepository {
    fun observeSchedulesForPet(petId: Long): Flow<List<FeedingSchedule>>

    fun observeAllSchedules(): Flow<List<FeedingSchedule>>

    fun observeEnabledSchedules(): Flow<List<FeedingSchedule>>

    suspend fun getSchedule(scheduleId: Long): FeedingSchedule?

    /**
     * Next enabled feeding at or after [nowEpochSec] (epoch seconds),
     * day-of-week aware; null when nothing fires within the next week.
     */
    suspend fun getNextFeed(nowEpochSec: Long): FeedingSchedule?

    /** Inserts when [FeedingSchedule.id] is 0, updates otherwise; returns the schedule id. */
    suspend fun upsertSchedule(schedule: FeedingSchedule): Long

    /** No-op when the schedule does not exist. Logs survive with a null scheduleId. */
    suspend fun deleteSchedule(scheduleId: Long)

    suspend fun setEnabled(scheduleId: Long, enabled: Boolean)
}
