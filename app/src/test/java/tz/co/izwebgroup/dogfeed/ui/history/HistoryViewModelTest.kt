package tz.co.izwebgroup.dogfeed.ui.history

import androidx.paging.PagingSource
import androidx.paging.PagingState
import tz.co.izwebgroup.dogfeed.data.local.dao.TimelineEntry
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.domain.FakePetRepository
import tz.co.izwebgroup.dogfeed.domain.FakeScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.epochMillis
import tz.co.izwebgroup.dogfeed.domain.feedingLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * ViewModel tests over in-memory fakes: the chip list, the filter→query
 * composition (paging re-query per selection), and the weekly summary numbers
 * against seeded logs. No Robolectric needed — the DAO-level paging query is
 * covered by LogDaoTest; here we verify the screen's wiring on top of it.
 */
class HistoryViewModelTest {

    private class FakeHistoryLogRepository : LogRepository {
        data class Query(val petId: Long?, val from: LocalDate?, val to: LocalDate?)

        val logs = mutableListOf<FeedingLog>()
        val observeHistoryCalls = mutableListOf<Query>()

        fun seed(vararg items: FeedingLog) {
            logs += items
        }

        override fun observeTimeline(day: LocalDate): Flow<List<TimelineEntry>> =
            flowOf(emptyList())

        override fun observeHistory(
            petId: Long?,
            from: LocalDate?,
            to: LocalDate?,
        ): PagingSource<Int, FeedingLog> {
            observeHistoryCalls += Query(petId, from, to)
            val snapshot = logs.toList()
            val fromMillis = from?.startOfDayMillis()
            // Mirrors DefaultLogRepository: the DAO's toMillis is exclusive.
            val toMillis = to?.plusDays(1)?.startOfDayMillis()
            return object : PagingSource<Int, FeedingLog>() {
                override fun getRefreshKey(state: PagingState<Int, FeedingLog>): Int? = null

                override suspend fun load(
                    params: PagingSource.LoadParams<Int>,
                ): PagingSource.LoadResult<Int, FeedingLog> {
                    val filtered = snapshot
                        .filter { log ->
                            (petId == null || log.petId == petId) &&
                                (fromMillis == null || log.plannedAt >= fromMillis) &&
                                (toMillis == null || log.plannedAt < toMillis)
                        }
                        .sortedByDescending { it.plannedAt }
                    return LoadResult.Page(filtered, prevKey = null, nextKey = null)
                }
            }
        }

        override suspend fun getLogsSince(fromMillis: Long, petId: Long?): List<FeedingLog> =
            logs.filter { it.plannedAt >= fromMillis && (petId == null || it.petId == petId) }

        override suspend fun getLogForOccurrence(scheduleId: Long, plannedAt: Long): FeedingLog? =
            null

        override suspend fun insertLog(log: FeedingLog): Long = 1L

        override suspend fun markLogged(
            logId: Long,
            status: FeedingStatus,
            actualAtMillis: Long?,
        ) = Unit
    }

    private val bella = Pet(id = 1L, name = "Bella", photoUri = null, notes = null)
    private val max = Pet(id = 2L, name = "Max", photoUri = null, notes = null)

    /**
     * Drives [HistoryViewModel.pagedHistory] (collecting it is what starts
     * the pager) until the repository has seen [expectedCalls] queries.
     */
    private suspend fun CoroutineScope.awaitPagingQueries(
        viewModel: HistoryViewModel,
        repository: FakeHistoryLogRepository,
        expectedCalls: Int,
    ) {
        val job = launch { viewModel.pagedHistory.collect { } }
        try {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (repository.observeHistoryCalls.size < expectedCalls) {
                if (System.nanoTime() > deadline) {
                    fail(
                        "Timed out waiting for $expectedCalls observeHistory call(s); " +
                            "saw ${repository.observeHistoryCalls}",
                    )
                }
                yield()
                delay(5)
            }
        } finally {
            job.cancel()
        }
    }

    @Test
    fun `chips are All, This week, then one per pet`() = runBlocking {
        val pets = FakePetRepository().apply { seed(bella, max) }
        val viewModel = HistoryViewModel(FakeHistoryLogRepository(), pets, FakeScheduleRepository())

        assertEquals(
            listOf("All", "This week", "Bella", "Max"),
            viewModel.chips.first().map { it.label },
        )
    }

    @Test
    fun `the All filter queries unbounded history`() = runBlocking {
        val repository = FakeHistoryLogRepository()
        val viewModel = HistoryViewModel(repository, FakePetRepository(), FakeScheduleRepository())

        awaitPagingQueries(viewModel, repository, expectedCalls = 1)

        assertEquals(
            listOf(FakeHistoryLogRepository.Query(null, null, null)),
            repository.observeHistoryCalls,
        )
    }

    @Test
    fun `the This week filter bounds the query from Monday through today`() = runBlocking {
        val repository = FakeHistoryLogRepository()
        val viewModel = HistoryViewModel(repository, FakePetRepository(), FakeScheduleRepository())
        viewModel.onFilterSelected(HistoryChip("This week", HistoryFilter.ThisWeek))

        awaitPagingQueries(viewModel, repository, expectedCalls = 1)

        val today = LocalDate.now()
        assertEquals(
            listOf(
                FakeHistoryLogRepository.Query(
                    petId = null,
                    from = today.with(DayOfWeek.MONDAY),
                    to = today,
                ),
            ),
            repository.observeHistoryCalls,
        )
    }

    @Test
    fun `a pet chip re-queries with that pet and no date bounds`() = runBlocking {
        val repository = FakeHistoryLogRepository()
        val viewModel = HistoryViewModel(repository, FakePetRepository(), FakeScheduleRepository())

        awaitPagingQueries(viewModel, repository, expectedCalls = 1) // initial: All
        viewModel.onFilterSelected(HistoryChip("Max", HistoryFilter.ForPet(2L)))

        awaitPagingQueries(viewModel, repository, expectedCalls = 2)

        assertEquals(
            listOf(
                FakeHistoryLogRepository.Query(null, null, null),
                FakeHistoryLogRepository.Query(petId = 2L, from = null, to = null),
            ),
            repository.observeHistoryCalls,
        )
    }

    @Test
    fun `the weekly summary matches the seeded logs`() = runBlocking {
        val repository = FakeHistoryLogRepository()
        val monday = LocalDate.now().with(DayOfWeek.MONDAY)
        repository.seed(
            feedingLog(petId = 1L, plannedAt = epochMillis(monday, LocalTime.of(7, 30)), status = FeedingStatus.FED),
            feedingLog(petId = 1L, plannedAt = epochMillis(monday, LocalTime.of(18, 0)), status = FeedingStatus.LATE),
            feedingLog(petId = 1L, plannedAt = epochMillis(monday.plusDays(1), LocalTime.of(12, 30)), status = FeedingStatus.SKIPPED),
            feedingLog(petId = 2L, plannedAt = epochMillis(monday.plusDays(1), LocalTime.of(18, 10)), status = FeedingStatus.FED),
            feedingLog(petId = 2L, plannedAt = epochMillis(monday.plusDays(2), LocalTime.of(8, 0)), status = FeedingStatus.MISSED),
            // Last week: getLogsSince starts at Monday, so it must not appear.
            feedingLog(petId = 1L, plannedAt = epochMillis(monday.minusDays(1), LocalTime.of(7, 30)), status = FeedingStatus.FED),
        )
        val pets = FakePetRepository().apply { seed(bella, max) }
        val viewModel = HistoryViewModel(repository, pets, FakeScheduleRepository())

        val summary = viewModel.weeklySummary.first()

        assertEquals(monday, summary.weekStart)
        assertEquals(2, summary.onTime) // Bella Mon FED + Max Tue FED
        assertEquals(4, summary.decided) // FED + LATE + FED + MISSED; SKIPPED excluded
        assertEquals(0.5, summary.ratio!!, 1e-9)
        assertEquals(
            listOf(PerPetOnTime("Bella", 1, 2), PerPetOnTime("Max", 1, 2)),
            summary.perPet,
        )
        assertEquals(listOf(2, 1, 1, 0, 0, 0, 0), summary.dailyBuckets)
    }
}

private fun LocalDate.startOfDayMillis(): Long =
    ZonedDateTime.of(this, LocalTime.MIDNIGHT, ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
