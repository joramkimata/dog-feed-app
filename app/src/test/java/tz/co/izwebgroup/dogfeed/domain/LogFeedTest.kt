package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.domain.usecase.LogFeed
import tz.co.izwebgroup.dogfeed.domain.usecase.LogFeedRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class LogFeedTest {

    private val logRepository = FakeLogRepository()
    private val scheduleRepository = FakeScheduleRepository()
    private val reminderScheduler = FakeReminderScheduler()
    private val logFeed = LogFeed(logRepository, scheduleRepository, reminderScheduler)

    private val at = LocalDateTime.of(2026, 12, 21, 7, 30) // Monday 07:30
    private val atMillis = millisOf(at)

    @Test
    fun `quick-log path marks the existing log and returns its id`() = runBlocking {
        logRepository.seed(feedingLog(id = 42L, petId = 1L, plannedAt = atMillis))

        val result = logFeed(
            LogFeedRequest(logId = 42L, petId = 1L, status = FeedingStatus.FED, at = at),
        )

        assertEquals(42L, result)
        assertEquals(
            listOf(FakeLogRepository.MarkLoggedCall(42L, FeedingStatus.FED, atMillis)),
            logRepository.markLoggedCalls,
        )
        assertTrue(logRepository.insertedLogs.isEmpty())
        assertTrue(reminderScheduler.onFeedLoggedCalls.isEmpty())
    }

    @Test
    fun `quick-log of a fed feeding records the actual time`() = runBlocking {
        logFeed(LogFeedRequest(logId = 1L, petId = 1L, status = FeedingStatus.FED, at = at))
        assertEquals(atMillis, logRepository.markLoggedCalls.single().actualAtMillis)
    }

    @Test
    fun `quick-log of a late feeding records the actual time`() = runBlocking {
        logFeed(LogFeedRequest(logId = 1L, petId = 1L, status = FeedingStatus.LATE, at = at))
        assertEquals(atMillis, logRepository.markLoggedCalls.single().actualAtMillis)
    }

    @Test
    fun `quick-log of a skipped feeding has no actual time`() = runBlocking {
        logFeed(LogFeedRequest(logId = 1L, petId = 1L, status = FeedingStatus.SKIPPED, at = at))
        assertNull(logRepository.markLoggedCalls.single().actualAtMillis)
    }

    @Test
    fun `quick-log of a missed feeding has no actual time`() = runBlocking {
        logFeed(LogFeedRequest(logId = 1L, petId = 1L, status = FeedingStatus.MISSED, at = at))
        assertNull(logRepository.markLoggedCalls.single().actualAtMillis)
    }

    @Test
    fun `schedule path plans at the schedule's time and uses the schedule's pet`() = runBlocking {
        scheduleRepository.seed(
            schedule(
                id = 7L,
                petId = 3L,
                timeOfDay = LocalTime.of(8, 0),
            ),
        )

        val result = logFeed(
            LogFeedRequest(
                scheduleId = 7L,
                petId = 99L, // must be ignored: the schedule's pet wins
                status = FeedingStatus.FED,
                note = "ate it all",
                at = at,
            ),
        )

        assertEquals(1, logRepository.insertedLogs.size)
        val inserted = logRepository.insertedLogs.single()
        assertEquals(result, inserted.id)
        assertEquals(7L, inserted.scheduleId)
        assertEquals(3L, inserted.petId)
        assertEquals(epochMillis(at.toLocalDate(), LocalTime.of(8, 0)), inserted.plannedAt)
        assertEquals(FeedingStatus.FED, inserted.status)
        assertEquals("ate it all", inserted.note)
        assertEquals(atMillis, inserted.actualAt)
        assertEquals(listOf(7L), reminderScheduler.onFeedLoggedCalls)
        assertTrue(logRepository.markLoggedCalls.isEmpty())
    }

    @Test
    fun `schedule path for a skipped feeding has no actual time`() = runBlocking {
        scheduleRepository.seed(schedule(id = 7L, petId = 3L))

        logFeed(
            LogFeedRequest(scheduleId = 7L, petId = 99L, status = FeedingStatus.SKIPPED, at = at),
        )

        assertNull(logRepository.insertedLogs.single().actualAt)
        assertEquals(listOf(7L), reminderScheduler.onFeedLoggedCalls)
    }

    @Test
    fun `ad-hoc path plans at the request time and uses the request pet`() = runBlocking {
        val result = logFeed(
            LogFeedRequest(petId = 5L, status = FeedingStatus.LATE, at = at),
        )

        assertEquals(1, logRepository.insertedLogs.size)
        val inserted = logRepository.insertedLogs.single()
        assertEquals(result, inserted.id)
        assertNull(inserted.scheduleId)
        assertEquals(5L, inserted.petId)
        assertEquals(atMillis, inserted.plannedAt)
        assertEquals(FeedingStatus.LATE, inserted.status)
        assertEquals(listOf<Long?>(null), reminderScheduler.onFeedLoggedCalls)
    }

    @Test
    fun `a schedule id that no longer exists falls back to ad-hoc`() = runBlocking {
        // Schedule was deleted between UI open and save; FK SET_NULL semantics.
        logFeed(
            LogFeedRequest(scheduleId = 404L, petId = 5L, status = FeedingStatus.FED, at = at),
        )

        val inserted = logRepository.insertedLogs.single()
        assertNull(inserted.scheduleId)
        assertEquals(5L, inserted.petId)
        assertEquals(atMillis, inserted.plannedAt)
        assertEquals(listOf<Long?>(null), reminderScheduler.onFeedLoggedCalls)
    }
}
