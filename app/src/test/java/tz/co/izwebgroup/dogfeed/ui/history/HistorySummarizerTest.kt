package tz.co.izwebgroup.dogfeed.ui.history

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.domain.epochMillis
import tz.co.izwebgroup.dogfeed.domain.feedingLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/**
 * Pure tests for the History weekly summary card: the on-time ratio must keep
 * OnTimeCalculator semantics (FED / (FED + LATE + MISSED), SKIPPED excluded)
 * and the bar chart buckets count decided feedings per day, Monday first.
 */
class HistorySummarizerTest {

    // Wednesday, Dec 23 2026 — mid-week, so the Mon..Sun window has room.
    private val today = LocalDate.of(2026, 12, 23)
    private val monday = LocalDate.of(2026, 12, 21)

    private val bella = Pet(id = 1L, name = "Bella", photoUri = null, notes = null)
    private val max = Pet(id = 2L, name = "Max", photoUri = null, notes = null)
    private val zoe = Pet(id = 3L, name = "Zoe", photoUri = null, notes = null)

    private fun log(
        day: LocalDate,
        hour: Int,
        status: FeedingStatus,
        petId: Long = 1L,
    ) = feedingLog(
        petId = petId,
        plannedAt = epochMillis(day, LocalTime.of(hour, 0)),
        status = status,
    )

    @Test
    fun `ratio counts decided feedings only, excluding deliberate skips`() {
        val summary = HistorySummarizer.summarize(
            listOf(
                log(monday, 7, FeedingStatus.FED),
                log(monday, 18, FeedingStatus.LATE),
                log(monday.plusDays(1), 12, FeedingStatus.SKIPPED),
                log(monday.plusDays(1), 18, FeedingStatus.MISSED, petId = 2L),
            ),
            listOf(bella, max),
            today,
        )

        assertEquals(1, summary.onTime)
        assertEquals(3, summary.decided)
        assertEquals(1.0 / 3.0, summary.ratio!!, 1e-9)
    }

    @Test
    fun `a week with nothing decided has a null ratio`() {
        val summary = HistorySummarizer.summarize(
            listOf(log(monday, 12, FeedingStatus.SKIPPED)),
            listOf(bella),
            today,
        )

        assertEquals(0, summary.decided)
        assertNull(summary.ratio)
    }

    @Test
    fun `logs outside the current week are excluded`() {
        val summary = HistorySummarizer.summarize(
            listOf(
                log(monday.minusDays(1), 7, FeedingStatus.MISSED), // Sunday Dec 20: last week
                log(monday.plusDays(7), 7, FeedingStatus.MISSED),  // next Monday
                log(monday, 7, FeedingStatus.FED),
            ),
            listOf(bella),
            today,
        )

        assertEquals(1, summary.decided)
        assertEquals(monday, summary.weekStart)
    }

    @Test
    fun `per-pet breakdown follows pet order and skips pets without decided feedings`() {
        val summary = HistorySummarizer.summarize(
            listOf(
                log(monday, 7, FeedingStatus.FED),
                log(monday, 18, FeedingStatus.LATE),
                log(monday.plusDays(1), 8, FeedingStatus.FED, petId = 2L),
            ),
            listOf(bella, max, zoe), // Zoe has no logs this week
            today,
        )

        assertEquals(
            listOf(PerPetOnTime("Bella", 1, 2), PerPetOnTime("Max", 1, 1)),
            summary.perPet,
        )
    }

    @Test
    fun `daily buckets count decided feedings per day, Monday first`() {
        val summary = HistorySummarizer.summarize(
            listOf(
                log(monday, 7, FeedingStatus.FED),
                log(monday, 18, FeedingStatus.LATE),
                log(monday.plusDays(1), 12, FeedingStatus.SKIPPED), // not counted
                log(monday.plusDays(1), 18, FeedingStatus.MISSED, petId = 2L),
                log(monday.plusDays(6), 18, FeedingStatus.FED, petId = 2L), // Sunday
            ),
            listOf(bella, max),
            today,
        )

        // Mon: FED + LATE; Tue: MISSED (the SKIPPED lunch doesn't count); Sun: FED.
        assertEquals(listOf(2, 1, 0, 0, 0, 0, 1), summary.dailyBuckets)
    }
}
