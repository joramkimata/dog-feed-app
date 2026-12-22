package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.domain.usecase.ReconcileMissedFeedings
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Tests for [ReconcileMissedFeedings] (T2.4): unlogged past-due occurrences
 * become MISSED logs, repeated runs are idempotent, and every pass re-arms
 * the alarm engine. The test JVM runs pinned to TZ=UTC, but every
 * zone-sensitive assertion passes an explicit [ZoneId] and builds expected
 * instants explicitly instead of leaning on the default zone.
 *
 * Count note: the reconcile window is inclusive on both ends (today plus
 * [ReconcileMissedFeedings.WINDOW_DAYS] days back = WINDOW_DAYS + 1 calendar
 * days), so a daily schedule contributes 8 occurrences per pass — the same
 * 0..7 offset rule [NextTriggerCalculator.pastOccurrencesBefore] applies.
 */
class ReconcileMissedFeedingsTest {

    private val logRepository = FakeLogRepository()
    private val scheduleRepository = FakeScheduleRepository()
    private val reminderScheduler = FakeReminderScheduler()
    private val quietHoursStore = FakeQuietHoursStore()
    private val reconcileMissedFeedings =
        ReconcileMissedFeedings(logRepository, scheduleRepository, reminderScheduler, quietHoursStore)

    private val utc: ZoneId = ZoneId.of("UTC")

    private fun utcMillis(dateTime: LocalDateTime): Long =
        dateTime.atZone(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun utcMillis(epochUtc: String): Long = Instant.parse(epochUtc).toEpochMilli()

    /** Daily 18:00 schedule; the UTC tests pin `now` past today's firing. */
    private fun dailySixPm(id: Long, petId: Long, enabled: Boolean = true) = schedule(
        id = id,
        petId = petId,
        timeOfDay = LocalTime.of(18, 0),
        repeatDays = ALL_DAYS,
        enabled = enabled,
    )

    @Test
    fun `marks every unlogged past due occurrence in the window`() = runBlocking {
        scheduleRepository.seed(dailySixPm(id = 10L, petId = 1L))
        val now = LocalDateTime.of(2026, 12, 21, 20, 0) // Monday, two hours after 18:00

        val result = reconcileMissedFeedings(now = now, zone = utc)

        // Daily schedule over the inclusive eight-day window: 8 occurrences,
        // newest first (Mon 12-21, then Sun 12-20, ... back to Mon 12-14).
        assertEquals(8, result.markedMissed)
        assertEquals(8, logRepository.insertedLogs.size)
        assertEquals(
            utcMillis(LocalDateTime.of(2026, 12, 21, 18, 0)),
            logRepository.insertedLogs[0].plannedAt,
        )
        assertEquals(
            utcMillis(LocalDateTime.of(2026, 12, 20, 18, 0)),
            logRepository.insertedLogs[1].plannedAt,
        )
        for (log in logRepository.insertedLogs) {
            assertEquals(10L, log.scheduleId)
            assertEquals(1L, log.petId)
            assertNull(log.actualAt)
            assertEquals(FeedingStatus.MISSED, log.status)
            assertNull(log.note)
        }
    }

    @Test
    fun `a second pass marks nothing new`() = runBlocking {
        scheduleRepository.seed(dailySixPm(id = 10L, petId = 1L))
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        assertEquals(8, reconcileMissedFeedings(now = now, zone = utc).markedMissed)
        assertEquals(0, reconcileMissedFeedings(now = now, zone = utc).markedMissed)
        assertEquals(8, logRepository.insertedLogs.size)
    }

    @Test
    fun `an occurrence inside the grace period is left unmarked`() = runBlocking {
        scheduleRepository.seed(dailySixPm(id = 10L, petId = 1L))
        // 15 minutes after today's 18:00 firing: inside the 30-minute grace.
        val now = LocalDateTime.of(2026, 12, 21, 18, 15)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        assertEquals(7, result.markedMissed) // every day but today
        val plannedAts = logRepository.insertedLogs.map { it.plannedAt }.toSet()
        assertFalse(plannedAts.contains(utcMillis(LocalDateTime.of(2026, 12, 21, 18, 0))))
        assertTrue(plannedAts.contains(utcMillis(LocalDateTime.of(2026, 12, 20, 18, 0))))
    }

    @Test
    fun `an existing fed log suppresses its occurrence`() = runBlocking {
        scheduleRepository.seed(dailySixPm(id = 10L, petId = 1L))
        logRepository.seed(
            feedingLog(
                scheduleId = 10L,
                petId = 1L,
                plannedAt = utcMillis(LocalDateTime.of(2026, 12, 20, 18, 0)),
                status = FeedingStatus.FED,
                actualAt = utcMillis(LocalDateTime.of(2026, 12, 20, 18, 5)),
            ),
        )
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        assertEquals(7, result.markedMissed) // yesterday suppressed, today marked
        val plannedAts = logRepository.insertedLogs.map { it.plannedAt }.toSet()
        assertFalse(plannedAts.contains(utcMillis(LocalDateTime.of(2026, 12, 20, 18, 0))))
        assertTrue(plannedAts.contains(utcMillis(LocalDateTime.of(2026, 12, 21, 18, 0))))
    }

    @Test
    fun `a skipped log also suppresses its occurrence`() = runBlocking {
        scheduleRepository.seed(dailySixPm(id = 10L, petId = 1L))
        logRepository.seed(
            feedingLog(
                scheduleId = 10L,
                petId = 1L,
                plannedAt = utcMillis(LocalDateTime.of(2026, 12, 21, 18, 0)),
                status = FeedingStatus.SKIPPED,
            ),
        )
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        assertEquals(7, result.markedMissed) // today suppressed, yesterday marked
        val plannedAts = logRepository.insertedLogs.map { it.plannedAt }.toSet()
        assertFalse(plannedAts.contains(utcMillis(LocalDateTime.of(2026, 12, 21, 18, 0))))
        assertTrue(plannedAts.contains(utcMillis(LocalDateTime.of(2026, 12, 20, 18, 0))))
    }

    @Test
    fun `disabled schedules contribute no occurrences`() = runBlocking {
        scheduleRepository.seed(
            dailySixPm(id = 10L, petId = 1L),
            dailySixPm(id = 11L, petId = 2L, enabled = false),
        )
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        // Only the enabled schedule's eight occurrences are marked.
        assertEquals(8, result.markedMissed)
        assertTrue(logRepository.insertedLogs.all { it.scheduleId == 10L && it.petId == 1L })
    }

    @Test
    fun `concurrent passes do not double mark an occurrence`() = runBlocking {
        scheduleRepository.seed(dailySixPm(id = 10L, petId = 1L))
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)
        val inner = FakeLogRepository()
        // Suspend inside getLogsSince so both passes read before either
        // inserts; without the use case's mutex this double-marks all 8.
        val slowLogs = object : LogRepository by inner {
            override suspend fun getLogsSince(fromMillis: Long, petId: Long?): List<FeedingLog> {
                delay(50)
                return inner.getLogsSince(fromMillis, petId)
            }
        }
        val reconcile = ReconcileMissedFeedings(
            slowLogs, scheduleRepository, reminderScheduler, quietHoursStore,
        )

        val results = awaitAll(
            async { reconcile(now = now, zone = utc) },
            async { reconcile(now = now, zone = utc) },
        )

        assertEquals(8, results.sumOf { it.markedMissed })
        assertEquals(8, inner.insertedLogs.size)
        assertEquals(
            8,
            inner.insertedLogs.map { it.scheduleId to it.plannedAt }.toSet().size,
        )
    }

    @Test
    fun `every pass reschedules all alarms exactly once`() = runBlocking {
        scheduleRepository.seed(dailySixPm(id = 10L, petId = 1L))
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        reconcileMissedFeedings(now = now, zone = utc)
        reconcileMissedFeedings(now = now, zone = utc)

        assertEquals(2, reminderScheduler.rescheduleAllCalls.size)
    }

    @Test
    fun `spring forward day still marks the nonexistent two thirty firing`() = runBlocking {
        val ny: ZoneId = ZoneId.of("America/New_York")
        scheduleRepository.seed(
            schedule(id = 10L, petId = 1L, timeOfDay = LocalTime.of(2, 30)),
        )
        val now = LocalDateTime.of(2026, 3, 8, 10, 0) // NY wall clock, after the gap

        val result = reconcileMissedFeedings(now = now, zone = ny)

        assertEquals(8, result.markedMissed)
        // Today's 02:30 does not exist: ZonedDateTime shifts past the gap to
        // 03:30 EDT == 07:30 UTC, so the instant is unambiguous.
        assertEquals(
            utcMillis("2026-03-08T07:30:00Z"),
            logRepository.insertedLogs[0].plannedAt,
        )
        // Yesterday predates the transition and sits on EST (-05:00).
        assertEquals(
            utcMillis("2026-03-07T07:30:00Z"),
            logRepository.insertedLogs[1].plannedAt,
        )
        // Eight distinct instants: the gap neither duplicates nor drops one.
        assertEquals(8, logRepository.insertedLogs.map { it.plannedAt }.toSet().size)
    }

    @Test
    fun `fall back day marks the first pass of the ambiguous one thirty firing`() = runBlocking {
        val ny: ZoneId = ZoneId.of("America/New_York")
        scheduleRepository.seed(
            schedule(id = 10L, petId = 1L, timeOfDay = LocalTime.of(1, 30)),
        )
        val now = LocalDateTime.of(2026, 11, 1, 10, 0) // NY wall clock, after the fall-back

        val result = reconcileMissedFeedings(now = now, zone = ny)

        assertEquals(8, result.markedMissed)
        // 01:30 happens twice on 2026-11-01; the earlier offset (EDT) wins:
        // 01:30-04:00 == 05:30 UTC (not 06:30Z). 10-31 is fully EDT too.
        assertEquals(
            utcMillis("2026-11-01T05:30:00Z"),
            logRepository.insertedLogs[0].plannedAt,
        )
        assertEquals(
            utcMillis("2026-10-31T05:30:00Z"),
            logRepository.insertedLogs[1].plannedAt,
        )
    }

    // --- createdAt guard (TASK-14) -------------------------------------------
    // A schedule must never accumulate MISSED rows for occurrences from
    // before it existed. The seeded helpers keep the createdAt = 0 default,
    // so every test above already proves the legacy (guard-exempt) path is
    // unchanged; these prove the stamped path.

    @Test
    fun `a schedule created today leaves the prior week unmarked`() = runBlocking {
        // Created Monday 2026-12-21 17:00 UTC, an hour before today's firing.
        scheduleRepository.seed(
            dailySixPm(id = 10L, petId = 1L).copy(
                createdAt = utcMillis(LocalDateTime.of(2026, 12, 21, 17, 0)),
            ),
        )
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        // Only today's 18:00 firing happened while the schedule existed.
        assertEquals(1, result.markedMissed)
        assertEquals(
            utcMillis(LocalDateTime.of(2026, 12, 21, 18, 0)),
            logRepository.insertedLogs.single().plannedAt,
        )
    }

    @Test
    fun `a schedule created after the last firing marks nothing`() = runBlocking {
        scheduleRepository.seed(
            dailySixPm(id = 10L, petId = 1L).copy(
                createdAt = utcMillis(LocalDateTime.of(2026, 12, 21, 18, 30)),
            ),
        )
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        assertEquals(0, result.markedMissed)
        assertEquals(0, logRepository.insertedLogs.size)
        // The healing pass still re-arms alarms.
        assertEquals(1, reminderScheduler.rescheduleAllCalls.size)
    }

    @Test
    fun `a schedule older than the window marks exactly like a legacy one`() = runBlocking {
        scheduleRepository.seed(
            dailySixPm(id = 10L, petId = 1L).copy(
                // Stamped 30 days back — outside the 7-day window entirely.
                createdAt = utcMillis(LocalDateTime.of(2026, 11, 21, 0, 0)),
            ),
        )
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        // Same eight occurrences a createdAt = 0 legacy row marks.
        assertEquals(8, reconcileMissedFeedings(now = now, zone = utc).markedMissed)
    }

    @Test
    fun `an occurrence exactly at createdAt is still markable`() = runBlocking {
        scheduleRepository.seed(
            dailySixPm(id = 10L, petId = 1L).copy(
                // Stamped exactly at today's firing: the schedule existed.
                createdAt = utcMillis(LocalDateTime.of(2026, 12, 21, 18, 0)),
            ),
        )
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        assertEquals(1, result.markedMissed)
        assertEquals(
            utcMillis(LocalDateTime.of(2026, 12, 21, 18, 0)),
            logRepository.insertedLogs.single().plannedAt,
        )
    }

    // --- Quiet hours (T3.5) -------------------------------------------------
    // The shared FakeQuietHoursStore defaults to QuietHours.DEFAULT
    // (disabled), so every test above already proves the disabled path is
    // unchanged; these prove the enabled path suppresses marking.

    @Test
    fun `quiet hours suppress missed-marking for schedules inside the window`() = runBlocking {
        scheduleRepository.seed(
            schedule(id = 10L, petId = 1L, timeOfDay = LocalTime.of(23, 0)),
        )
        quietHoursStore.set(
            QuietHours(enabled = true, start = LocalTime.of(22, 0), end = LocalTime.of(6, 0)),
        )
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        // The 23:00 feeding sits inside the quiet window: the scheduler
        // never reminds it, so the pass must never mark it MISSED either.
        assertEquals(0, result.markedMissed)
        assertEquals(0, logRepository.insertedLogs.size)
        // The trailing rescheduleAll still runs — quiet hours change the
        // alarm plan, not the healing pass.
        assertEquals(1, reminderScheduler.rescheduleAllCalls.size)
    }

    @Test
    fun `quiet hours skip only the schedules inside the window`() = runBlocking {
        scheduleRepository.seed(
            schedule(id = 10L, petId = 1L, timeOfDay = LocalTime.of(23, 0)), // quiet
            schedule(id = 11L, petId = 1L, timeOfDay = LocalTime.of(18, 0)), // not quiet
        )
        quietHoursStore.set(
            QuietHours(enabled = true, start = LocalTime.of(22, 0), end = LocalTime.of(6, 0)),
        )
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        // Daily schedule over the inclusive eight-day window: only the
        // 18:00 one marks; the 23:00 one stays untouched.
        assertEquals(8, result.markedMissed)
        assertTrue(logRepository.insertedLogs.all { it.scheduleId == 11L })
    }

    @Test
    fun `wrap-around window suppresses the early-morning schedule too`() = runBlocking {
        scheduleRepository.seed(
            schedule(id = 10L, petId = 1L, timeOfDay = LocalTime.of(5, 0)),
        )
        quietHoursStore.set(
            QuietHours(enabled = true, start = LocalTime.of(22, 0), end = LocalTime.of(6, 0)),
        )
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        // 05:00 is inside the 22:00-06:00 wrap window.
        assertEquals(0, result.markedMissed)
    }

    @Test
    fun `quiet hours turned off again restores normal marking`() = runBlocking {
        scheduleRepository.seed(
            schedule(id = 10L, petId = 1L, timeOfDay = LocalTime.of(23, 0)),
        )
        quietHoursStore.set(
            QuietHours(enabled = true, start = LocalTime.of(22, 0), end = LocalTime.of(6, 0)),
        )
        quietHoursStore.set(QuietHours.DEFAULT) // user switches quiet hours off
        val now = LocalDateTime.of(2026, 12, 21, 20, 0)

        val result = reconcileMissedFeedings(now = now, zone = utc)

        // 23:00 daily at 20:00 `now`: today's occurrence hasn't happened
        // yet, so the window contributes the 7 past days (the 18:00 helper
        // schedules get 8 because today's 18:00 is already past).
        assertEquals(7, result.markedMissed)
    }
}
