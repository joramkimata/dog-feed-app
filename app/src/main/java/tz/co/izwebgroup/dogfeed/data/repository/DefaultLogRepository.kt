package tz.co.izwebgroup.dogfeed.data.repository

import androidx.paging.PagingSource
import tz.co.izwebgroup.dogfeed.data.local.dao.LogDao
import tz.co.izwebgroup.dogfeed.data.local.dao.TimelineEntry
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultLogRepository @Inject constructor(
    private val logDao: LogDao,
) : LogRepository {

    override fun observeTimeline(day: LocalDate): Flow<List<TimelineEntry>> =
        logDao.observeTimeline(day.startMillis(), day.plusDays(1).startMillis())

    override fun observeHistory(
        petId: Long?,
        from: LocalDate?,
        to: LocalDate?,
    ): PagingSource<Int, FeedingLog> = logDao.observeHistory(
        petId,
        from?.startMillis(),
        // The DAO's toMillis is exclusive, but [to] is an inclusive day.
        to?.plusDays(1)?.startMillis(),
    )

    override suspend fun getLogsSince(fromMillis: Long, petId: Long?): List<FeedingLog> =
        logDao.getLogsSince(fromMillis, petId)

    override suspend fun getLogForOccurrence(scheduleId: Long, plannedAt: Long): FeedingLog? =
        logDao.getLogForOccurrence(scheduleId, plannedAt)

    override suspend fun insertLog(log: FeedingLog): Long = logDao.insert(log)

    override suspend fun markLogged(logId: Long, status: FeedingStatus, actualAtMillis: Long?) =
        logDao.markLogged(logId, status, actualAtMillis)
}

/** Start of this local day as epoch millis, in the system time zone. */
private fun LocalDate.startMillis(): Long =
    ZonedDateTime.of(this, LocalTime.MIDNIGHT, ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
