package tz.co.izwebgroup.dogfeed.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek

/** Bit rules must match FeedingSchedule's doc: bit 0 = Sunday ... bit 6 = Saturday. */
class RepeatDaysTest {

    @Test
    fun `each day maps to its strftime percent-w bit`() {
        assertEquals(1, setOf(DayOfWeek.SUNDAY).toRepeatDayBits())
        assertEquals(2, setOf(DayOfWeek.MONDAY).toRepeatDayBits())
        assertEquals(4, setOf(DayOfWeek.TUESDAY).toRepeatDayBits())
        assertEquals(8, setOf(DayOfWeek.WEDNESDAY).toRepeatDayBits())
        assertEquals(16, setOf(DayOfWeek.THURSDAY).toRepeatDayBits())
        assertEquals(32, setOf(DayOfWeek.FRIDAY).toRepeatDayBits())
        assertEquals(64, setOf(DayOfWeek.SATURDAY).toRepeatDayBits())
    }

    @Test
    fun `empty set is mask zero and zero maps back to empty`() {
        assertEquals(0, emptySet<DayOfWeek>().toRepeatDayBits())
        assertEquals(emptySet<DayOfWeek>(), repeatDaysFromBits(0))
    }

    @Test
    fun `weekdays round-trip through the mask`() {
        val weekdays = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        )
        assertEquals(weekdays, repeatDaysFromBits(weekdays.toRepeatDayBits()))
        assertEquals(DayOfWeek.entries.toSet(), repeatDaysFromBits(0x7F))
    }
}
