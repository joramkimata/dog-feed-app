package tz.co.izwebgroup.dogfeed.ui.home

import tz.co.izwebgroup.dogfeed.data.local.dao.TimelineEntry
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.domain.FakePetRepository
import tz.co.izwebgroup.dogfeed.domain.FakeScheduleRepository
import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * [LogRepository] fake with a *working* [observeTimeline] — unlike the domain
 * suite's [tz.co.izwebgroup.dogfeed.domain.FakeLogRepository], which always emits
 * an empty list. Logs live in a state flow joined against the pet and schedule
 * fakes (mirroring the DAO's join), so writes re-emit and the HomeViewModel
 * tests can prove that logging updates the timeline in place.
 */
class TestLogRepository(
    private val pets: FakePetRepository,
    private val schedules: FakeScheduleRepository,
) : LogRepository {

    data class MarkLoggedCall(
        val logId: Long,
        val status: FeedingStatus,
        val actualAtMillis: Long?,
    )

    private val state = MutableStateFlow<List<FeedingLog>>(emptyList())
    private var nextId = 1L

    /** Every log handed to [insertLog], with the id this fake assigned. */
    val insertedLogs = mutableListOf<FeedingLog>()

    /** Every [markLogged] call, in order. */
    val markLoggedCalls = mutableListOf<MarkLoggedCall>()

    fun seed(vararg items: FeedingLog) {
        state.value = state.value + items.map { log ->
            val id = if (log.id == 0L) nextId++ else log.id
            if (id >= nextId) nextId = id + 1
            log.copy(id = id)
        }
    }

    override fun observeTimeline(day: LocalDate): Flow<List<TimelineEntry>> =
        combine(state, pets.observePets(), schedules.observeAllSchedules()) {
            logList, petList, scheduleList ->
            val petNames = petList.associate { it.id to it.name }
            val scheduleById = scheduleList.associateBy { it.id }
            logList
                .filter { log ->
                    Instant.ofEpochMilli(log.plannedAt)
                        .atZone(ZoneId.systemDefault()).toLocalDate() == day
                }
                .sortedBy { it.plannedAt }
                .map { log ->
                    val schedule = log.scheduleId?.let { scheduleById[it] }
                    TimelineEntry(
                        log = log,
                        petName = petNames[log.petId].orEmpty(),
                        petPhotoUri = null,
                        scheduleTimeOfDay = schedule?.timeOfDay,
                        schedulePortionGrams = schedule?.portionGrams,
                        scheduleFoodType = schedule?.foodType,
                    )
                }
        }

    override fun observeHistory(
        petId: Long?,
        from: LocalDate?,
        to: LocalDate?,
    ): PagingSource<Int, FeedingLog> = NoPagingSource

    override suspend fun getLogsSince(fromMillis: Long, petId: Long?): List<FeedingLog> =
        state.value.filter { log ->
            log.plannedAt >= fromMillis && (petId == null || log.petId == petId)
        }

    override suspend fun getLogForOccurrence(scheduleId: Long, plannedAt: Long): FeedingLog? =
        state.value.firstOrNull { it.scheduleId == scheduleId && it.plannedAt == plannedAt }

    override suspend fun insertLog(log: FeedingLog): Long {
        val id = if (log.id == 0L) nextId++ else log.id
        val stored = log.copy(id = id)
        state.value = state.value + stored
        insertedLogs += stored
        return id
    }

    override suspend fun markLogged(logId: Long, status: FeedingStatus, actualAtMillis: Long?) {
        markLoggedCalls += MarkLoggedCall(logId, status, actualAtMillis)
        state.value = state.value.map { log ->
            if (log.id == logId) log.copy(status = status, actualAt = actualAtMillis) else log
        }
    }

    private object NoPagingSource : PagingSource<Int, FeedingLog>() {
        override fun getRefreshKey(state: PagingState<Int, FeedingLog>): Int? = null

        override suspend fun load(
            params: PagingSource.LoadParams<Int>,
        ): PagingSource.LoadResult<Int, FeedingLog> =
            throw UnsupportedOperationException("observeHistory is not used by Home tests")
    }
}
