package tz.co.izwebgroup.dogfeed.data.local

import androidx.paging.PagingSource
import tz.co.izwebgroup.dogfeed.data.local.dao.TimelineEntry
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class LogDaoTest : BaseDaoTest() {

    private val day = LocalDate.of(2026, 12, 21) // a Monday, arbitrary but fixed
    private val dayStart: Long = ZonedDateTime.of(day, LocalTime.MIDNIGHT, ZoneId.systemDefault())
        .toInstant().toEpochMilli()
    private val dayEnd: Long = dayStart + 24 * 3_600_000L

    private suspend fun newPet(name: String): Long =
        petDao.insert(Pet(name = name, photoUri = null, notes = null))

    private suspend fun newSchedule(petId: Long, time: LocalTime): Long = scheduleDao.insert(
        FeedingSchedule(
            petId = petId,
            timeOfDay = time,
            repeatDays = 0b0011111,
            portionGrams = 180,
            foodType = FoodType.DRY,
        )
    )

    private fun log(petId: Long, scheduleId: Long?, plannedAt: Long, status: FeedingStatus) =
        FeedingLog(
            scheduleId = scheduleId,
            petId = petId,
            plannedAt = plannedAt,
            actualAt = if (status == FeedingStatus.FED) plannedAt + 600_000 else null,
            status = status,
            note = null,
        )

    /** Drains a PagingSource page by page and returns every row in load order. */
    private suspend fun drainPaging(source: PagingSource<Int, FeedingLog>, pageSize: Int): List<FeedingLog> {
        var params: PagingSource.LoadParams<Int> =
            PagingSource.LoadParams.Refresh(null, pageSize, false)
        val all = mutableListOf<FeedingLog>()
        while (true) {
            when (val result = source.load(params)) {
                is PagingSource.LoadResult.Page -> {
                    all += result.data
                    val nextKey = result.nextKey ?: return all
                    // `Next` was renamed to `Append` in paging 3.5.
                    params = PagingSource.LoadParams.Append(nextKey, pageSize, false)
                }
                is PagingSource.LoadResult.Error -> throw result.throwable
                is PagingSource.LoadResult.Invalid ->
                    throw IllegalStateException("PagingSource was invalidated mid-drain")
            }
        }
    }

    @Test
    fun `timeline joins pet and schedule and only returns the given day`() = runBlocking {
        val bella = newPet("Bella")
        val max = newPet("Max")
        val bellaSchedule = newSchedule(bella, LocalTime.of(8, 0))
        val maxSchedule = newSchedule(max, LocalTime.of(18, 0))

        logDao.insert(log(bella, bellaSchedule, dayStart + 8 * 3_600_000L, FeedingStatus.FED))
        logDao.insert(log(max, maxSchedule, dayStart + 18 * 3_600_000L, FeedingStatus.MISSED))
        // Outside the queried day, both earlier and later.
        logDao.insert(log(bella, bellaSchedule, dayStart - 3_600_000L, FeedingStatus.FED))
        logDao.insert(log(bella, bellaSchedule, dayEnd + 3_600_000L, FeedingStatus.SKIPPED))

        val timeline: List<TimelineEntry> = logDao.observeTimeline(dayStart, dayEnd).first()

        assertEquals(2, timeline.size)
        assertEquals(listOf(8, 18), timeline.map { it.log.plannedAt.getHoursUtcHours() })
        assertEquals(listOf("Bella", "Max"), timeline.map { it.petName })
        assertEquals(FeedingStatus.FED, timeline[0].log.status)
        assertEquals(FeedingStatus.MISSED, timeline[1].log.status)
        assertEquals(LocalTime.of(8, 0), timeline[0].scheduleTimeOfDay)
        assertEquals(180, timeline[0].schedulePortionGrams)
        assertEquals(FoodType.DRY, timeline[0].scheduleFoodType)
        assertEquals(LocalTime.of(18, 0), timeline[1].scheduleTimeOfDay)
    }

    private fun Long.getHoursUtcHours(): Int {
        val zdt = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(this), ZoneId.systemDefault())
        return zdt.hour
    }

    @Test
    fun `timeline keeps logs whose schedule was deleted with null schedule fields`() = runBlocking {
        val bella = newPet("Bella")
        val scheduleId = newSchedule(bella, LocalTime.of(8, 0))
        logDao.insert(log(bella, scheduleId, dayStart + 8 * 3_600_000L, FeedingStatus.FED))

        scheduleDao.delete(scheduleDao.observeForPet(bella).first().single())

        val entry = logDao.observeTimeline(dayStart, dayEnd).first().single()
        assertEquals("Bella", entry.petName)
        assertNull(entry.log.scheduleId)
        assertNull(entry.scheduleTimeOfDay)
        assertNull(entry.schedulePortionGrams)
        assertNull(entry.scheduleFoodType)
    }

    @Test
    fun `history pages newest first across all pets`() = runBlocking {
        val bella = newPet("Bella")
        val max = newPet("Max")
        // 25 logs, one per hour going back from dayStart; alternating pets.
        repeat(25) { i ->
            val petId = if (i % 2 == 0) bella else max
            logDao.insert(
                log(
                    petId = petId,
                    scheduleId = null,
                    plannedAt = dayStart - i * 3_600_000L,
                    status = FeedingStatus.FED,
                )
            )
        }

        // First page only.
        val firstPage = logDao.observeHistory(petId = null, fromMillis = null, toMillis = null)
            .load(PagingSource.LoadParams.Refresh(null, 10, false))
        assertTrue(firstPage is PagingSource.LoadResult.Page)
        with(firstPage as PagingSource.LoadResult.Page) {
            assertEquals(10, data.size)
            // Room pages by offset, so the next key is the row offset.
            assertEquals(10, nextKey)
            // Newest first: the most recently planned log leads.
            assertEquals(dayStart - 3_600_000L * 0, data.first().plannedAt)
        }

        // Full drain respects the same ordering and ends cleanly.
        val all = drainPaging(logDao.observeHistory(null, null, null), pageSize = 10)
        assertEquals(25, all.size)
        assertEquals(all.map { it.plannedAt }.sortedDescending(), all.map { it.plannedAt })
    }

    @Test
    fun `history filters by pet and date range`() = runBlocking {
        val bella = newPet("Bella")
        val max = newPet("Max")
        // Bella: 3 logs inside [dayStart, dayEnd); Max: 2 inside, plus one outside.
        repeat(3) { i ->
            logDao.insert(log(bella, null, dayStart + (i + 1) * 3_600_000L, FeedingStatus.FED))
        }
        repeat(2) { i ->
            logDao.insert(log(max, null, dayStart + (i + 1) * 3_600_000L, FeedingStatus.SKIPPED))
        }
        logDao.insert(log(max, null, dayEnd + 3_600_000L, FeedingStatus.FED))

        val bellaOnly = drainPaging(
            logDao.observeHistory(petId = bella, fromMillis = null, toMillis = null), pageSize = 10
        )
        assertEquals(3, bellaOnly.size)
        assertTrue(bellaOnly.all { it.petId == bella })

        val inRange = drainPaging(
            logDao.observeHistory(petId = null, fromMillis = dayStart, toMillis = dayEnd), pageSize = 10
        )
        assertEquals(5, inRange.size)
        assertTrue(inRange.all { it.plannedAt in dayStart until dayEnd })
    }

    @Test
    fun `markLogged updates status and actual time`() = runBlocking {
        val bella = newPet("Bella")
        val scheduleId = newSchedule(bella, LocalTime.of(8, 0))
        val logId = logDao.insert(
            log(bella, scheduleId, dayStart + 8 * 3_600_000L, FeedingStatus.MISSED)
        )

        logDao.markLogged(logId, FeedingStatus.LATE, dayStart + 9 * 3_600_000L)

        val entry = logDao.observeTimeline(dayStart, dayEnd).first().single()
        assertEquals(FeedingStatus.LATE, entry.log.status)
        assertEquals(dayStart + 9 * 3_600_000L, entry.log.actualAt)
    }
}
