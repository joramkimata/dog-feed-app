package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    private val today = LocalDate.of(2026, 12, 21) // Monday
    private val yesterday = today.minusDays(1) // Sunday 2026-12-20
    private val twoDaysAgo = today.minusDays(2)
    private val threeDaysAgo = today.minusDays(3)
    private val tomorrow = today.plusDays(1)

    @Test
    fun `empty logs give a zero streak`() {
        assertEquals(0, StreakCalculator.computeStreak(emptyList(), today))
    }

    @Test
    fun `a single fed log today counts as one day`() {
        val streak = StreakCalculator.computeStreak(
            listOf(logOnDay(today)),
            today,
        )
        assertEquals(1, streak)
    }

    @Test
    fun `several fed logs on the same day still count as one day`() {
        val streak = StreakCalculator.computeStreak(
            listOf(logOnDay(today, id = 1), logOnDay(today, id = 2)),
            today,
        )
        assertEquals(1, streak)
    }

    @Test
    fun `three consecutive fed days give a streak of three`() {
        val streak = StreakCalculator.computeStreak(
            listOf(
                logOnDay(today, id = 1),
                logOnDay(yesterday, id = 2),
                logOnDay(twoDaysAgo, id = 3),
            ),
            today,
        )
        assertEquals(3, streak)
    }

    @Test
    fun `a skipped log today breaks the streak at zero`() {
        val streak = StreakCalculator.computeStreak(
            listOf(
                logOnDay(today, status = FeedingStatus.SKIPPED),
                logOnDay(yesterday),
            ),
            today,
        )
        assertEquals(0, streak)
    }

    @Test
    fun `a skipped day breaks the walk`() {
        val streak = StreakCalculator.computeStreak(
            listOf(
                logOnDay(today),
                logOnDay(yesterday, status = FeedingStatus.SKIPPED),
                logOnDay(twoDaysAgo),
            ),
            today,
        )
        assertEquals(1, streak)
    }

    @Test
    fun `a late day breaks the walk`() {
        val streak = StreakCalculator.computeStreak(
            listOf(
                logOnDay(today),
                logOnDay(yesterday, status = FeedingStatus.LATE),
                logOnDay(twoDaysAgo),
            ),
            today,
        )
        assertEquals(1, streak)
    }

    @Test
    fun `a missed day breaks the walk`() {
        val streak = StreakCalculator.computeStreak(
            listOf(
                logOnDay(today),
                logOnDay(yesterday, status = FeedingStatus.MISSED),
                logOnDay(twoDaysAgo),
            ),
            today,
        )
        assertEquals(1, streak)
    }

    @Test
    fun `a mixed-status day breaks the streak even with a fed log`() {
        val streak = StreakCalculator.computeStreak(
            listOf(
                logOnDay(yesterday, id = 1), // FED
                logOnDay(yesterday, id = 2, status = FeedingStatus.LATE),
                logOnDay(twoDaysAgo, id = 3),
            ),
            today, // today has no logs: walk starts at yesterday
        )
        assertEquals(0, streak)
    }

    @Test
    fun `today without logs starts the walk at yesterday`() {
        val streak = StreakCalculator.computeStreak(
            listOf(
                logOnDay(yesterday, id = 1),
                logOnDay(twoDaysAgo, id = 2),
            ),
            today,
        )
        assertEquals(2, streak)
    }

    @Test
    fun `a day with no logs at all stops the walk`() {
        val streak = StreakCalculator.computeStreak(
            listOf(
                logOnDay(today, id = 1),
                logOnDay(yesterday, id = 2),
                // twoDaysAgo has no logs: gap
                logOnDay(threeDaysAgo, id = 3),
            ),
            today,
        )
        assertEquals(2, streak)
    }

    @Test
    fun `future-dated logs are ignored`() {
        val streak = StreakCalculator.computeStreak(
            listOf(
                logOnDay(today, id = 1),
                logOnDay(tomorrow, id = 2),
                logOnDay(today.plusDays(2), id = 3),
            ),
            today,
        )
        assertEquals(1, streak)
    }

    @Test
    fun `only future-dated logs give a zero streak`() {
        val streak = StreakCalculator.computeStreak(
            listOf(logOnDay(tomorrow, id = 1)),
            today,
        )
        assertEquals(0, streak)
    }

    @Test
    fun `pet id does not affect the streak math`() {
        val streak = StreakCalculator.computeStreak(
            listOf(
                logOnDay(today, petId = 2L, id = 1),
                logOnDay(yesterday, petId = 3L, id = 2),
            ),
            today,
        )
        assertEquals(2, streak)
    }
}
