package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.domain.usecase.ComputeStreak
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ComputeStreakTest {

    private val logRepository = FakeLogRepository()
    private val computeStreak = ComputeStreak(logRepository)

    private val today = LocalDate.of(2026, 12, 21) // Monday
    private val yesterday = today.minusDays(1)
    private val twoDaysAgo = today.minusDays(2)

    @Test
    fun `loads all logs from the beginning and computes the streak`() = runBlocking {
        logRepository.seed(
            logOnDay(today, id = 1),
            logOnDay(yesterday, id = 2),
        )

        val streak = computeStreak(petId = null, today = today)

        assertEquals(2, streak)
        assertEquals(listOf(0L to null), logRepository.getLogsSinceCalls)
    }

    @Test
    fun `filters logs by pet when a pet id is given`() = runBlocking {
        logRepository.seed(
            logOnDay(today, petId = 1L, id = 1),
            logOnDay(yesterday, petId = 1L, id = 2),
            logOnDay(yesterday, petId = 2L, id = 3), // other pet: must not count toward pet 1
        )

        val petOne = computeStreak(petId = 1L, today = today)
        val petTwo = computeStreak(petId = 2L, today = today)

        assertEquals(2, petOne)
        assertEquals(1, petTwo)
        assertEquals(listOf(0L to 1L, 0L to 2L), logRepository.getLogsSinceCalls)
    }

    @Test
    fun `no logs gives a zero streak`() = runBlocking {
        assertEquals(0, computeStreak(petId = 1L, today = today))
    }

    @Test
    fun `a broken day cuts the streak`() = runBlocking {
        logRepository.seed(
            logOnDay(today, id = 1),
            logOnDay(yesterday, status = FeedingStatus.SKIPPED, id = 2),
            logOnDay(twoDaysAgo, id = 3),
        )

        assertEquals(1, computeStreak(petId = 1L, today = today))
    }
}
