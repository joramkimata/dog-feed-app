package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.domain.usecase.ObserveNextFeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Tests the pure companion [ObserveNextFeed.nextOccurrenceAfter]; the
 * repository wiring around it lives in the repository tests.
 */
class ObserveNextFeedTest {

    private val daily8am = schedule(timeOfDay = LocalTime.of(8, 0), repeatDays = ALL_DAYS)
    private val monday8am = schedule(id = 2L, timeOfDay = LocalTime.of(8, 0), repeatDays = MONDAY_BIT)

    @Test
    fun `finds the occurrence later the same day`() {
        val now = LocalDateTime.of(2026, 12, 21, 6, 30) // Monday 06:30
        assertEquals(
            LocalDateTime.of(2026, 12, 21, 8, 0),
            ObserveNextFeed.nextOccurrenceAfter(daily8am, now),
        )
    }

    @Test
    fun `rolls to tomorrow once today's time has passed`() {
        val now = LocalDateTime.of(2026, 12, 21, 8, 1) // Monday 08:01
        assertEquals(
            LocalDateTime.of(2026, 12, 22, 8, 0),
            ObserveNextFeed.nextOccurrenceAfter(daily8am, now),
        )
    }

    @Test
    fun `a weekly schedule is found on an upcoming matching day`() {
        // Monday-only schedule, asked on Tuesday: next firing is next Monday.
        val now = LocalDateTime.of(2026, 12, 22, 9, 0) // Tuesday
        assertEquals(
            LocalDateTime.of(2026, 12, 28, 8, 0), // Monday
            ObserveNextFeed.nextOccurrenceAfter(monday8am, now),
        )
    }

    @Test
    fun `a weekly schedule matching today fires today when still ahead`() {
        val now = LocalDateTime.of(2026, 12, 21, 7, 59) // Monday 07:59
        assertEquals(
            LocalDateTime.of(2026, 12, 21, 8, 0),
            ObserveNextFeed.nextOccurrenceAfter(monday8am, now),
        )
    }

    @Test
    fun `an occurrence exactly equal to now is not after it`() {
        // Mon+Wed schedule; now is exactly Monday 08:00, so today's slot is
        // skipped and the next occurrence is Wednesday.
        val monWed = schedule(
            id = 3L,
            timeOfDay = LocalTime.of(8, 0),
            repeatDays = MONDAY_BIT or WEDNESDAY_BIT,
        )
        val now = LocalDateTime.of(2026, 12, 21, 8, 0) // Monday 08:00 sharp
        assertEquals(
            LocalDateTime.of(2026, 12, 23, 8, 0), // Wednesday
            ObserveNextFeed.nextOccurrenceAfter(monWed, now),
        )
    }

    @Test
    fun `returns null when the only weekly occurrence already passed`() {
        // Monday-only schedule; now is Monday 10:00. The scan covers offsets
        // 0..6, so today's passed slot is the last chance within the window.
        val now = LocalDateTime.of(2026, 12, 21, 10, 0) // Monday 10:00
        assertNull(ObserveNextFeed.nextOccurrenceAfter(monday8am, now))
    }

    @Test
    fun `returns null at the exact moment of a passed-only weekly occurrence`() {
        val now = LocalDateTime.of(2026, 12, 21, 8, 0) // Monday 08:00 sharp
        assertNull(ObserveNextFeed.nextOccurrenceAfter(monday8am, now))
    }

    @Test
    fun `uses the sunday bit correctly at the week boundary`() {
        // Sunday-only schedule asked on Sunday 07:00 -> fires later today.
        val sunday = schedule(id = 4L, timeOfDay = LocalTime.of(8, 0), repeatDays = SUNDAY_BIT)
        val now = LocalDateTime.of(2026, 12, 20, 7, 0) // Sunday
        assertEquals(
            LocalDateTime.of(2026, 12, 20, 8, 0),
            ObserveNextFeed.nextOccurrenceAfter(sunday, now),
        )

        // Sunday-only schedule asked on Monday 09:00 -> next Sunday.
        val nowMonday = LocalDateTime.of(2026, 12, 21, 9, 0)
        assertEquals(
            LocalDateTime.of(2026, 12, 27, 8, 0), // Sunday
            ObserveNextFeed.nextOccurrenceAfter(sunday, nowMonday),
        )
    }
}
