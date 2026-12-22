package tz.co.izwebgroup.dogfeed.data.seed

import tz.co.izwebgroup.dogfeed.data.local.BaseDaoTest
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.repository.DefaultLogRepository
import tz.co.izwebgroup.dogfeed.data.repository.DefaultPetRepository
import tz.co.izwebgroup.dogfeed.data.repository.DefaultScheduleRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class SeedDataSourceTest : BaseDaoTest() {

    private fun seedDataSource() = SeedDataSource(
        DefaultPetRepository(petDao),
        DefaultScheduleRepository(scheduleDao),
        DefaultLogRepository(logDao),
    )

    /** Evening, so all five of today's feeding times have already passed. */
    private val evening = LocalDateTime.of(2026, 12, 21, 20, 0)

    @Test
    fun `seeds Bella and Max with five schedules and a week of logs`() = runBlocking {
        seedDataSource().seedIfEmpty(evening)

        val pets = petDao.observeAll().first()
        assertEquals(listOf("Bella", "Max"), pets.map { it.name })

        assertEquals(5, scheduleDao.observeAll().first().size)

        // 8 days x 5 slots: the full week plus today's five past feedings.
        val logs = logDao.getLogsSince(0L, null)
        assertEquals(40, logs.size)
        assertEquals(
            setOf(
                FeedingStatus.FED,
                FeedingStatus.SKIPPED,
                FeedingStatus.LATE,
                FeedingStatus.MISSED,
            ),
            logs.map { it.status }.toSet(),
        )
        // Bella owns 3 slots, Max 2.
        assertEquals(24, logs.count { it.petId == pets[0].id })
        assertEquals(16, logs.count { it.petId == pets[1].id })
        // Every stored log is tied to one of the seeded schedules.
        val scheduleIds = scheduleDao.observeAll().first().map { it.id }.toSet()
        assertEquals(emptyList<Long?>(), logs.map { it.scheduleId }.filter { it !in scheduleIds })
    }

    @Test
    fun `seeding twice does not duplicate rows`() = runBlocking {
        val seed = seedDataSource()
        seed.seedIfEmpty(evening)
        seed.seedIfEmpty(evening.plusDays(1))

        assertEquals(2, petDao.observeAll().first().size)
        assertEquals(5, scheduleDao.observeAll().first().size)
        assertEquals(40, logDao.getLogsSince(0L, null).size)
    }

    @Test
    fun `skips today's feedings whose time has not passed`() = runBlocking {
        // 07:45 — Bella's 07:30 breakfast is past; everything else today is not.
        seedDataSource().seedIfEmpty(LocalDateTime.of(2026, 12, 21, 7, 45))

        // 7 full days x 5 slots + today's breakfast.
        assertEquals(36, logDao.getLogsSince(0L, null).size)
    }
}
