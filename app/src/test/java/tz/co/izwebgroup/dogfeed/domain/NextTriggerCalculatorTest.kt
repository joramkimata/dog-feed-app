package tz.co.izwebgroup.dogfeed.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * DST-safety tests for [NextTriggerCalculator] (2026 US transitions in
 * America/New_York: spring forward Sun 2026-03-08 02:00 EST -> 03:00 EDT,
 * fall back Sun 2026-11-01 02:00 EDT -> 01:00 EST).
 *
 * The test JVM runs pinned to TZ=UTC (set on the Gradle test task), so no
 * expectation here relies on the default zone: every zone-sensitive assertion
 * passes an explicit [ZoneId.of] and compares epoch millis against an
 * explicit [Instant.parse] string instead of recomputing them through the
 * production code. The `now` arguments are plain [LocalDateTime] values read
 * as New York wall clock; [NextTriggerCalculator.nextTriggerMillis] resolves
 * them in the same zone, keeping wall-clock search and instant math aligned.
 */
class NextTriggerCalculatorTest {

    private val ny: ZoneId = ZoneId.of("America/New_York")

    /** Bit 6 = Saturday (DayOfWeek.SATURDAY.value = 6, 6 % 7 = 6). */
    private val saturdayBit: Int = 1 shl 6

    private fun millis(epochUtc: String): Long = Instant.parse(epochUtc).toEpochMilli()

    @Test
    fun `spring forward gap resolves to the first instant after the missing wall clock`() {
        // 2026-03-08 02:30 does not exist in New York: clocks jump 02:00 EST -> 03:00 EDT.
        val daily230 = schedule(id = 11L, timeOfDay = LocalTime.of(2, 30))
        val now = LocalDateTime.of(2026, 3, 8, 1, 0) // NY wall clock, EST

        // Wall-clock search still yields the nonexistent 02:30 occurrence...
        assertEquals(
            LocalDateTime.of(2026, 3, 8, 2, 30),
            NextTriggerCalculator.nextOccurrenceAfter(daily230, now),
        )
        // ...and atZone shifts it past the gap: 03:30 EDT == 07:30 UTC.
        assertEquals(
            millis("2026-03-08T07:30:00Z"),
            NextTriggerCalculator.nextTriggerMillis(daily230, now, ny),
        )
    }

    @Test
    fun `before spring forward a daily seven am firing is still on EST`() {
        val daily7am = schedule(id = 12L, timeOfDay = LocalTime.of(7, 0))
        val now = LocalDateTime.of(2026, 3, 7, 6, 0) // NY wall clock, day before the gap
        assertEquals(
            millis("2026-03-07T12:00:00Z"), // 07:00 EST (-05:00)
            NextTriggerCalculator.nextTriggerMillis(daily7am, now, ny),
        )
    }

    @Test
    fun `after spring forward the same daily schedule fires an hour earlier in UTC`() {
        val daily7am = schedule(id = 12L, timeOfDay = LocalTime.of(7, 0))
        val now = LocalDateTime.of(2026, 3, 7, 8, 0) // after 07:00, so the next day is asked
        assertEquals(
            millis("2026-03-08T11:00:00Z"), // 07:00 EDT (-04:00), past the gap
            NextTriggerCalculator.nextTriggerMillis(daily7am, now, ny),
        )
    }

    @Test
    fun `consecutive daily occurrences across spring forward are 23 hours apart`() {
        // Proves the math never adds a flat 86400000 ms: the two wall-clock
        // 07:00 firings straddle the gap, so their instants differ by 23 h.
        val daily7am = schedule(id = 12L, timeOfDay = LocalTime.of(7, 0))
        val before = checkNotNull(
            NextTriggerCalculator.nextTriggerMillis(
                daily7am, LocalDateTime.of(2026, 3, 7, 6, 0), ny,
            ),
        )
        val after = checkNotNull(
            NextTriggerCalculator.nextTriggerMillis(
                daily7am, LocalDateTime.of(2026, 3, 7, 8, 0), ny,
            ),
        )
        assertEquals(82_800_000L, after - before) // 23 h, not 24 h
    }

    @Test
    fun `fall back overlap fires on the first pass with the earlier offset`() {
        // 2026-11-01 01:30 happens twice in New York (01:30 EDT, then 01:30
        // EST); ZonedDateTime resolves an overlap with the earlier offset.
        val daily130 = schedule(id = 13L, timeOfDay = LocalTime.of(1, 30))
        val now = LocalDateTime.of(2026, 11, 1, 0, 30) // NY wall clock, EDT
        assertEquals(
            millis("2026-11-01T05:30:00Z"), // first pass, 01:30-04:00 (not 06:30Z)
            NextTriggerCalculator.nextTriggerMillis(daily130, now, ny),
        )
    }

    @Test
    fun `saturday only schedule wraps from sunday to the next saturday`() {
        val saturdays730 = schedule(
            id = 14L,
            timeOfDay = LocalTime.of(7, 30),
            repeatDays = saturdayBit, // 64
        )
        val now = LocalDateTime.of(2026, 12, 20, 12, 0) // Sunday, NY wall clock
        assertEquals(
            LocalDateTime.of(2026, 12, 26, 7, 30),
            NextTriggerCalculator.nextOccurrenceAfter(saturdays730, now),
        )
        assertEquals(
            millis("2026-12-26T12:30:00Z"), // December is EST (-05:00)
            NextTriggerCalculator.nextTriggerMillis(saturdays730, now, ny),
        )
    }

    @Test
    fun `a midnight schedule after the previous midnight fires at the next midnight`() {
        val midnight = schedule(id = 15L, timeOfDay = LocalTime.of(0, 0))
        val now = LocalDateTime.of(2026, 12, 21, 23, 59)
        assertEquals(
            LocalDateTime.of(2026, 12, 22, 0, 0),
            NextTriggerCalculator.nextOccurrenceAfter(midnight, now),
        )
    }

    @Test
    fun `a late night schedule fires the same day when now is just after midnight`() {
        val late = schedule(id = 16L, timeOfDay = LocalTime.of(23, 59))
        val now = LocalDateTime.of(2026, 12, 21, 0, 1)
        assertEquals(
            LocalDateTime.of(2026, 12, 21, 23, 59),
            NextTriggerCalculator.nextOccurrenceAfter(late, now),
        )
    }

    @Test
    fun `an occurrence exactly at now is skipped in favor of the next day`() {
        val daily730 = schedule(id = 17L, timeOfDay = LocalTime.of(7, 30))
        val now = LocalDateTime.of(2026, 12, 21, 7, 30) // exactly the firing time
        assertEquals(
            LocalDateTime.of(2026, 12, 22, 7, 30),
            NextTriggerCalculator.nextOccurrenceAfter(daily730, now),
        )
    }

    @Test
    fun `an empty repeat days mask yields no occurrence`() {
        val never = schedule(id = 18L, repeatDays = 0)
        val now = LocalDateTime.of(2026, 12, 21, 8, 0)
        assertNull(NextTriggerCalculator.nextOccurrenceAfter(never, now))
        assertNull(NextTriggerCalculator.nextTriggerMillis(never, now, ny))
    }

    @Test
    fun `sunday bit 0 lands on the next day when asked on saturday evening`() {
        val sundays730 = schedule(
            id = 19L,
            timeOfDay = LocalTime.of(7, 30),
            repeatDays = SUNDAY_BIT,
        )
        val now = LocalDateTime.of(2026, 12, 19, 20, 0) // Saturday evening
        assertEquals(
            LocalDateTime.of(2026, 12, 20, 7, 30), // Sunday next day
            NextTriggerCalculator.nextOccurrenceAfter(sundays730, now),
        )
        assertEquals(
            millis("2026-12-20T12:30:00Z"), // EST (-05:00)
            NextTriggerCalculator.nextTriggerMillis(sundays730, now, ny),
        )
    }

    @Test
    fun `plain snooze adds fifteen minutes when no transition is near`() {
        // 2026-12-21 is deep inside EST (-05:00), so 17:45 + 15 min is
        // 18:00 New York wall clock == 23:00 UTC.
        val now = LocalDateTime.of(2026, 12, 21, 17, 45) // NY wall clock
        assertEquals(
            millis("2026-12-21T23:00:00Z"),
            NextTriggerCalculator.snoozeTriggerMillis(now, ny),
        )
    }

    @Test
    fun `snooze across the spring forward gap shifts past the missing wall clock`() {
        // 01:50 + 15 min = wall clock 02:05, which does not exist on
        // 2026-03-08 (clocks jump 02:00 EST -> 03:00 EDT). atZone resolves
        // the gap by shifting past it, landing on 03:05 EDT (-04:00),
        // which equals 07:05 UTC either way the offset is chosen.
        val now = LocalDateTime.of(2026, 3, 8, 1, 50) // NY wall clock, EST
        assertEquals(
            millis("2026-03-08T07:05:00Z"),
            NextTriggerCalculator.snoozeTriggerMillis(now, ny),
        )
    }

    @Test
    fun `snooze into the fall back overlap keeps the earlier offset`() {
        // 00:50 + 15 min = wall clock 01:05, which happens twice on
        // 2026-11-01 (01:05 EDT, then 01:05 EST). atZone resolves an
        // overlap with the earlier offset, so the snooze lands on the
        // first pass, 01:05-04:00 == 05:05 UTC (not 06:05Z).
        val now = LocalDateTime.of(2026, 11, 1, 0, 50) // NY wall clock, EDT
        assertEquals(
            millis("2026-11-01T05:05:00Z"),
            NextTriggerCalculator.snoozeTriggerMillis(now, ny),
        )
    }

    @Test
    fun `a daily schedule lists the full seven day window newest first`() {
        // Offsets 0..7 span eight calendar days (today plus seven back),
        // and every 07:00 firing before noon lies inside the window.
        val daily7am = schedule(id = 20L, timeOfDay = LocalTime.of(7, 0))
        val now = LocalDateTime.of(2026, 12, 23, 12, 0) // Wednesday noon

        assertEquals(
            listOf(
                LocalDateTime.of(2026, 12, 23, 7, 0),
                LocalDateTime.of(2026, 12, 22, 7, 0),
                LocalDateTime.of(2026, 12, 21, 7, 0),
                LocalDateTime.of(2026, 12, 20, 7, 0),
                LocalDateTime.of(2026, 12, 19, 7, 0),
                LocalDateTime.of(2026, 12, 18, 7, 0),
                LocalDateTime.of(2026, 12, 17, 7, 0),
                LocalDateTime.of(2026, 12, 16, 7, 0),
            ),
            NextTriggerCalculator.pastOccurrencesBefore(daily7am, now),
        )
    }

    @Test
    fun `an occurrence later today than now is not in the past window`() {
        // Today's 07:00 has not happened yet at 06:00, so only the seven
        // earlier days remain: seven occurrences, not eight.
        val daily7am = schedule(id = 21L, timeOfDay = LocalTime.of(7, 0))
        val now = LocalDateTime.of(2026, 12, 23, 6, 0)

        val occurrences = NextTriggerCalculator.pastOccurrencesBefore(daily7am, now)

        assertEquals(7, occurrences.size)
        assertEquals(LocalDateTime.of(2026, 12, 22, 7, 0), occurrences.first())
    }

    @Test
    fun `an occurrence exactly at now is excluded from the past window`() {
        val daily7am = schedule(id = 22L, timeOfDay = LocalTime.of(7, 0))
        val now = LocalDateTime.of(2026, 12, 23, 7, 0) // exactly today's firing time

        val occurrences = NextTriggerCalculator.pastOccurrencesBefore(daily7am, now)

        assertEquals(7, occurrences.size) // strictly-before drops today's
        assertEquals(LocalDateTime.of(2026, 12, 22, 7, 0), occurrences.first())
    }

    @Test
    fun `a sunday only schedule matches only sunday inside the window`() {
        // Window dates 12-21..12-14 contain exactly one Sunday: 12-20.
        val sundays6pm = schedule(
            id = 23L,
            timeOfDay = LocalTime.of(18, 0),
            repeatDays = SUNDAY_BIT,
        )
        val now = LocalDateTime.of(2026, 12, 21, 12, 0) // Monday

        assertEquals(
            listOf(LocalDateTime.of(2026, 12, 20, 18, 0)),
            NextTriggerCalculator.pastOccurrencesBefore(sundays6pm, now),
        )
    }

    @Test
    fun `the past window stops seven days back`() {
        // Offset 7 reaches 12-14; 12-13 is one day too far and must not
        // appear even though it would also be a valid seven am slot.
        val daily7am = schedule(id = 24L, timeOfDay = LocalTime.of(7, 0))
        val now = LocalDateTime.of(2026, 12, 21, 12, 0)

        val occurrences = NextTriggerCalculator.pastOccurrencesBefore(daily7am, now)

        assertEquals(8, occurrences.size)
        assertEquals(LocalDateTime.of(2026, 12, 14, 7, 0), occurrences.last())
        assertFalse(occurrences.contains(LocalDateTime.of(2026, 12, 13, 7, 0)))
    }
}
