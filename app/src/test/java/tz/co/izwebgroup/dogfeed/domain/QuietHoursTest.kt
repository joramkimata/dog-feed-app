package tz.co.izwebgroup.dogfeed.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/**
 * Pure window math for [QuietHours] (T3.5): half-open `[start, end)`,
 * midnight wrap, empty window, and the disabled flag. The window is
 * wall-clock only, so these hold on every host timezone and across DST —
 * there is no zone to shift.
 */
class QuietHoursTest {

    private val night = QuietHours(enabled = true, start = LocalTime.of(22, 0), end = LocalTime.of(6, 0))
    private val day = QuietHours(enabled = true, start = LocalTime.of(9, 0), end = LocalTime.of(17, 0))

    @Test
    fun `same-day window is half open - start inclusive, end exclusive`() {
        assertTrue(day.contains(LocalTime.of(9, 0))) // exactly at start: quiet
        assertTrue(day.contains(LocalTime.of(12, 30)))
        assertFalse(day.contains(LocalTime.of(17, 0))) // exactly at end: not quiet
        assertFalse(day.contains(LocalTime.of(8, 59)))
        assertFalse(day.contains(LocalTime.of(23, 59)))
    }

    @Test
    fun `window wrapping midnight covers both ends of the day`() {
        assertTrue(night.contains(LocalTime.of(22, 0))) // at start
        assertTrue(night.contains(LocalTime.of(23, 30)))
        assertTrue(night.contains(LocalTime.of(0, 0))) // just past midnight
        assertTrue(night.contains(LocalTime.of(5, 59))) // just before end
        assertFalse(night.contains(LocalTime.of(6, 0))) // at end: not quiet
        assertFalse(night.contains(LocalTime.of(12, 0))) // middle of the day
        assertFalse(night.contains(LocalTime.of(21, 59))) // just before start
    }

    @Test
    fun `start equal to end is an empty window that never suppresses`() {
        val degenerate = QuietHours(enabled = true, start = LocalTime.of(8, 0), end = LocalTime.of(8, 0))
        assertFalse(degenerate.contains(LocalTime.of(8, 0)))
        assertFalse(degenerate.contains(LocalTime.of(7, 59)))
        assertFalse(degenerate.contains(LocalTime.of(8, 1)))
    }

    @Test
    fun `midnight-to-midnight degenerate window suppresses nothing`() {
        val degenerate = QuietHours(enabled = true, start = LocalTime.MIDNIGHT, end = LocalTime.MIDNIGHT)
        assertFalse(degenerate.contains(LocalTime.MIDNIGHT))
        assertFalse(degenerate.contains(LocalTime.NOON))
    }

    @Test
    fun `disabled window suppresses nothing whatever the times`() {
        val off = night.copy(enabled = false)
        assertFalse(off.contains(LocalTime.of(23, 0)))
        assertFalse(off.contains(LocalTime.of(0, 0)))
        assertFalse(off.contains(LocalTime.of(22, 0)))
    }

    @Test
    fun `one-minute wrap window still works`() {
        val tiny = QuietHours(enabled = true, start = LocalTime.of(23, 59), end = LocalTime.of(0, 1))
        assertTrue(tiny.contains(LocalTime.of(23, 59)))
        assertTrue(tiny.contains(LocalTime.of(0, 0)))
        assertFalse(tiny.contains(LocalTime.of(0, 1)))
        assertFalse(tiny.contains(LocalTime.of(23, 58)))
    }

    @Test
    fun `default is disabled with a staged night window`() {
        assertFalse(QuietHours.DEFAULT.enabled)
        assertFalse(QuietHours.DEFAULT.contains(LocalTime.of(23, 0)))
    }
}
