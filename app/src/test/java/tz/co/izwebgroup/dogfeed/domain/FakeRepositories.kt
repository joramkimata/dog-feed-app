package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.dao.TimelineEntry
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.data.repository.PetRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * Hand-rolled in-memory fakes for the domain use-case tests: no mock library,
 * no device. Every fake records the calls it receives so tests can assert on
 * interaction (not just end state).
 */

class FakePetRepository : PetRepository {
    private val pets = linkedMapOf<Long, Pet>()
    private val state = MutableStateFlow<List<Pet>>(emptyList())

    fun seed(vararg items: Pet) {
        items.forEach { pets[it.id] = it }
        publish()
    }

    private fun publish() {
        state.value = pets.values.toList()
    }

    override fun observePets(): Flow<List<Pet>> = state

    override fun observePet(petId: Long): Flow<Pet?> =
        state.map { list -> list.firstOrNull { it.id == petId } }

    override suspend fun getPet(petId: Long): Pet? = pets[petId]

    override suspend fun upsertPet(pet: Pet): Long {
        val id = if (pet.id == 0L) (pets.keys.maxOrNull() ?: 0L) + 1L else pet.id
        pets[id] = pet.copy(id = id)
        publish()
        return id
    }

    override suspend fun deletePet(petId: Long) {
        pets.remove(petId)
        publish()
    }
}

class FakeScheduleRepository : ScheduleRepository {
    private val schedules = linkedMapOf<Long, FeedingSchedule>()
    private val state = MutableStateFlow<List<FeedingSchedule>>(emptyList())
    private var nextId = 1L

    /** (scheduleId, enabled) pairs in call order. */
    val enabledCalls = mutableListOf<Pair<Long, Boolean>>()

    fun seed(vararg items: FeedingSchedule) {
        items.forEach {
            schedules[it.id] = it
            if (it.id >= nextId) nextId = it.id + 1
        }
        publish()
    }

    private fun publish() {
        state.value = schedules.values.toList()
    }

    override fun observeSchedulesForPet(petId: Long): Flow<List<FeedingSchedule>> =
        state.map { list -> list.filter { it.petId == petId } }

    override fun observeAllSchedules(): Flow<List<FeedingSchedule>> = state

    override fun observeEnabledSchedules(): Flow<List<FeedingSchedule>> =
        state.map { list -> list.filter { it.enabled } }

    override suspend fun getSchedule(scheduleId: Long): FeedingSchedule? = schedules[scheduleId]

    /**
     * Minimal stand-in for the DAO's day-of-week-aware query: the earliest
     * occurrence within the next 7 days among enabled schedules. Same bit rule
     * as the production query (bit 0 = Sunday).
     */
    override suspend fun getNextFeed(nowEpochSec: Long): FeedingSchedule? {
        val now = java.time.Instant.ofEpochSecond(nowEpochSec)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
        return schedules.values
            .filter { it.enabled }
            .mapNotNull { schedule ->
                tz.co.izwebgroup.dogfeed.domain.usecase.ObserveNextFeed
                    .nextOccurrenceAfter(schedule, now)?.let { it to schedule }
            }
            .minByOrNull { it.first }
            ?.second
    }

    override suspend fun upsertSchedule(schedule: FeedingSchedule): Long {
        val id = if (schedule.id == 0L) nextId++ else schedule.id
        schedules[id] = schedule.copy(id = id)
        publish()
        return id
    }

    override suspend fun deleteSchedule(scheduleId: Long) {
        schedules.remove(scheduleId)
        publish()
    }

    override suspend fun setEnabled(scheduleId: Long, enabled: Boolean) {
        enabledCalls += scheduleId to enabled
        schedules[scheduleId]?.let {
            schedules[scheduleId] = it.copy(enabled = enabled)
        }
        publish()
    }
}

class FakeLogRepository : LogRepository {
    data class MarkLoggedCall(
        val logId: Long,
        val status: FeedingStatus,
        val actualAtMillis: Long?,
    )

    private val logs = mutableListOf<FeedingLog>()
    private var nextId = 1L

    /** Every log handed to [insertLog], with the id the fake assigned. */
    val insertedLogs = mutableListOf<FeedingLog>()

    /** Every [markLogged] call, in order. */
    val markLoggedCalls = mutableListOf<MarkLoggedCall>()

    /** (fromMillis, petId) pairs passed to [getLogsSince], in call order. */
    val getLogsSinceCalls = mutableListOf<Pair<Long, Long?>>()

    fun seed(vararg items: FeedingLog) {
        items.forEach { log ->
            val id = if (log.id == 0L) nextId++ else log.id
            logs += log.copy(id = id)
            if (id >= nextId) nextId = id + 1
        }
    }

    override fun observeTimeline(day: LocalDate): Flow<List<TimelineEntry>> = flowOf(emptyList())

    override fun observeHistory(
        petId: Long?,
        from: LocalDate?,
        to: LocalDate?,
    ): PagingSource<Int, FeedingLog> = NoPagingSource

    override suspend fun getLogsSince(fromMillis: Long, petId: Long?): List<FeedingLog> {
        getLogsSinceCalls += fromMillis to petId
        return logs.filter { log ->
            log.plannedAt >= fromMillis && (petId == null || log.petId == petId)
        }
    }

    override suspend fun getLogForOccurrence(scheduleId: Long, plannedAt: Long): FeedingLog? =
        logs.firstOrNull { it.scheduleId == scheduleId && it.plannedAt == plannedAt }

    override suspend fun insertLog(log: FeedingLog): Long {
        val id = if (log.id == 0L) nextId++ else log.id
        val stored = log.copy(id = id)
        logs += stored
        insertedLogs += stored
        return id
    }

    override suspend fun markLogged(logId: Long, status: FeedingStatus, actualAtMillis: Long?) {
        markLoggedCalls += MarkLoggedCall(logId, status, actualAtMillis)
        val index = logs.indexOfFirst { it.id == logId }
        if (index >= 0) {
            logs[index] = logs[index].copy(status = status, actualAt = actualAtMillis)
        }
    }

    private object NoPagingSource : PagingSource<Int, FeedingLog>() {
        override fun getRefreshKey(state: PagingState<Int, FeedingLog>): Int? = null

        override suspend fun load(
            params: PagingSource.LoadParams<Int>,
        ): PagingSource.LoadResult<Int, FeedingLog> =
            throw UnsupportedOperationException("observeHistory is not used by domain tests")
    }
}

class FakeReminderScheduler : ReminderScheduler {
    /** One entry per [rescheduleAll] call. */
    val rescheduleAllCalls = mutableListOf<Unit>()

    /** Schedule ids passed to [reschedule], in call order. */
    val rescheduleCalls = mutableListOf<Long>()

    /** Schedule ids passed to [onFeedLogged] (null = ad-hoc meal), in call order. */
    val onFeedLoggedCalls = mutableListOf<Long?>()

    /** Schedule ids passed to [snooze], in call order. */
    val snoozeCalls = mutableListOf<Long>()

    override suspend fun snooze(scheduleId: Long) {
        snoozeCalls += scheduleId
    }

    override suspend fun rescheduleAll() {
        rescheduleAllCalls += Unit
    }

    override suspend fun reschedule(scheduleId: Long) {
        rescheduleCalls += scheduleId
    }

    override suspend fun onFeedLogged(scheduleId: Long?) {
        onFeedLoggedCalls += scheduleId
    }
}
