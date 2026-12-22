package tz.co.izwebgroup.dogfeed.data.repository

import androidx.paging.PagingSource
import tz.co.izwebgroup.dogfeed.data.local.dao.TimelineEntry
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface LogRepository {
    /** Timeline entries whose planned time falls on [day] (local day), pet+schedule joined. */
    fun observeTimeline(day: LocalDate): Flow<List<TimelineEntry>>

    /**
     * History, newest first, paged. Null [petId], [from], or [to] mean "no filter";
     * both bounds are local days and inclusive (the whole of [to] is included).
     */
    fun observeHistory(
        petId: Long?,
        from: LocalDate?,
        to: LocalDate?,
    ): PagingSource<Int, FeedingLog>

    /** All logs planned at or after [fromMillis] (epoch millis), optionally one pet. */
    suspend fun getLogsSince(fromMillis: Long, petId: Long? = null): List<FeedingLog>

    /** Log tied to one schedule occurrence (same plannedAt), if any; null otherwise. */
    suspend fun getLogForOccurrence(scheduleId: Long, plannedAt: Long): FeedingLog?

    suspend fun insertLog(log: FeedingLog): Long

    suspend fun markLogged(logId: Long, status: FeedingStatus, actualAtMillis: Long?)
}
