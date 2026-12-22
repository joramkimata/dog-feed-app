package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class OnTimeCalculatorTest {

    private val day = LocalDate.of(2026, 12, 21) // Monday

    private fun log(status: FeedingStatus, id: Long) =
        logOnDay(day.plusDays(id), status, id = id)

    @Test
    fun `empty logs give a null ratio`() {
        assertNull(OnTimeCalculator.onTimeRatio(emptyList()))
    }

    @Test
    fun `all-skipped logs give a null ratio`() {
        val ratio = OnTimeCalculator.onTimeRatio(
            listOf(
                log(FeedingStatus.SKIPPED, 1),
                log(FeedingStatus.SKIPPED, 2),
            ),
        )
        assertNull(ratio)
    }

    @Test
    fun `three fed plus one late is three quarters`() {
        val ratio = OnTimeCalculator.onTimeRatio(
            listOf(
                log(FeedingStatus.FED, 1),
                log(FeedingStatus.FED, 2),
                log(FeedingStatus.FED, 3),
                log(FeedingStatus.LATE, 4),
            ),
        )
        assertEquals(0.75, ratio!!, 1e-9)
    }

    @Test
    fun `skipped never counts on either side`() {
        val ratio = OnTimeCalculator.onTimeRatio(
            listOf(
                log(FeedingStatus.FED, 1),
                log(FeedingStatus.SKIPPED, 2),
                log(FeedingStatus.MISSED, 3),
            ),
        )
        assertEquals(0.5, ratio!!, 1e-9)
    }

    @Test
    fun `all fed is one`() {
        val ratio = OnTimeCalculator.onTimeRatio(
            listOf(
                log(FeedingStatus.FED, 1),
                log(FeedingStatus.FED, 2),
            ),
        )
        assertEquals(1.0, ratio!!, 1e-9)
    }

    @Test
    fun `only missed is zero`() {
        val ratio = OnTimeCalculator.onTimeRatio(
            listOf(
                log(FeedingStatus.MISSED, 1),
                log(FeedingStatus.MISSED, 2),
            ),
        )
        assertEquals(0.0, ratio!!, 1e-9)
    }

    @Test
    fun `only late is zero but not null`() {
        val ratio = OnTimeCalculator.onTimeRatio(listOf(log(FeedingStatus.LATE, 1)))
        assertEquals(0.0, ratio!!, 1e-9)
    }
}
