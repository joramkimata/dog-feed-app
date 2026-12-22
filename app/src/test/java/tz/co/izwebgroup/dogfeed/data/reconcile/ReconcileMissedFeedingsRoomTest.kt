package tz.co.izwebgroup.dogfeed.data.reconcile

import tz.co.izwebgroup.dogfeed.data.local.BaseDaoTest
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.repository.DefaultLogRepository
import tz.co.izwebgroup.dogfeed.data.repository.DefaultPetRepository
import tz.co.izwebgroup.dogfeed.data.repository.DefaultScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.FakeQuietHoursStore
import tz.co.izwebgroup.dogfeed.domain.FakeReminderScheduler
import tz.co.izwebgroup.dogfeed.domain.usecase.LogFeed
import tz.co.izwebgroup.dogfeed.domain.usecase.LogFeedRequest
import tz.co.izwebgroup.dogfeed.domain.usecase.ReconcileMissedFeedings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * T2.4 done-when at the data layer: the reconcile use case running against
 * the real Room database, and the timeline query the Phase 3 screens will
 * consume showing the MISSED entry. (The History/timeline screens themselves
 * land in Phase 3 / T3.3, so this is the strongest proof available today.)
 */
class ReconcileMissedFeedingsRoomTest : BaseDaoTest() {

    private val zone: ZoneId = ZoneOffset.UTC
    private val now = LocalDateTime.of(2026, 12, 21, 20, 0) // Monday evening
    private val today = LocalDate.of(2026, 12, 21)
    private val yesterday = today.minusDays(1)

    private lateinit var logRepository: DefaultLogRepository
    private lateinit var scheduleRepository: DefaultScheduleRepository
    private lateinit var reminderScheduler: FakeReminderScheduler
    private lateinit var reconcile: ReconcileMissedFeedings
    private lateinit var logFeed: LogFeed

    private var petId: Long = 0

    @Before
    fun setUpRepositories() {
        val petRepository = DefaultPetRepository(petDao)
        logRepository = DefaultLogRepository(logDao)
        scheduleRepository = DefaultScheduleRepository(scheduleDao)
        reminderScheduler = FakeReminderScheduler()
        reconcile = ReconcileMissedFeedings(
            logRepository, scheduleRepository, reminderScheduler, FakeQuietHoursStore(),
        )
        logFeed = LogFeed(logRepository, scheduleRepository, reminderScheduler)
    }

    private suspend fun seedBellaAndDailyDinner(): Long {
        petId = petDao.insert(Pet(name = "Bella", photoUri = null, notes = null))
        val scheduleId = scheduleRepository.upsertSchedule(
            FeedingSchedule(
                petId = petId,
                timeOfDay = LocalTime.of(18, 0),
                repeatDays = 127,
                portionGrams = 200,
                foodType = FoodType.DRY,
            ),
        )
        return scheduleId
    }

    private fun millisOf(dateTime: LocalDateTime): Long =
        dateTime.atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `marks yesterday missed and the timeline query shows it`() = runBlocking {
        val scheduleId = seedBellaAndDailyDinner()
        // Today's 18:00 was fed on time; yesterday's never got logged.
        logRepository.insertLog(
            FeedingLog(
                scheduleId = scheduleId,
                petId = petId,
                plannedAt = millisOf(LocalDateTime.of(today, LocalTime.of(18, 0))),
                actualAt = millisOf(LocalDateTime.of(today, LocalTime.of(18, 5))),
                status = FeedingStatus.FED,
                note = null,
            ),
        )

        val result = reconcile(now, zone)

        // Today's 18:00 is logged; the other 7 window occurrences (yesterday
        // back through 7 days ago) are unlogged and past the grace period.
        assertEquals(7, result.markedMissed)
        val yesterdayTimeline = logRepository.observeTimeline(yesterday).first()
        assertEquals(1, yesterdayTimeline.size)
        val entry = yesterdayTimeline.single()
        assertEquals(FeedingStatus.MISSED, entry.log.status)
        assertNull(entry.log.actualAt)
        assertEquals("Bella", entry.petName)
        assertEquals(millisOf(LocalDateTime.of(yesterday, LocalTime.of(18, 0))), entry.log.plannedAt)
        // Today's FED row is untouched and still renders as today's timeline.
        val todayTimeline = logRepository.observeTimeline(today).first()
        assertEquals(FeedingStatus.FED, todayTimeline.single().log.status)
    }

    @Test
    fun `second pass changes nothing`() = runBlocking {
        seedBellaAndDailyDinner()

        val first = reconcile(now, zone)
        // Daily schedule, no logs: the whole 7-day window plus today is past due.
        assertEquals(8, first.markedMissed)
        val rowsAfterFirst = logRepository.getLogsSince(0L)
        assertEquals(8, rowsAfterFirst.size)

        val second = reconcile(now, zone)

        assertEquals(0, second.markedMissed)
        val rowsAfterSecond = logRepository.getLogsSince(0L)
        assertEquals(rowsAfterFirst.size, rowsAfterSecond.size)
        assertEquals(
            rowsAfterFirst.map { it.copy(id = 0L) }.sortedBy { it.plannedAt },
            rowsAfterSecond.map { it.copy(id = 0L) }.sortedBy { it.plannedAt },
        )
        assertEquals(2, reminderScheduler.rescheduleAllCalls.size)
    }

    @Test
    fun `a schedule created mid-window only marks later occurrences`() = runBlocking {
        petId = petDao.insert(Pet(name = "Bella", photoUri = null, notes = null))
        // Created Monday 12:00 UTC — after last week's 18:00 firings, before
        // today's. The createdAt guard (TASK-14) must let exactly one through.
        scheduleRepository.upsertSchedule(
            FeedingSchedule(
                petId = petId,
                timeOfDay = LocalTime.of(18, 0),
                repeatDays = 127,
                portionGrams = 200,
                foodType = FoodType.DRY,
                createdAt = millisOf(LocalDateTime.of(today, LocalTime.of(12, 0))),
            ),
        )

        val result = reconcile(now, zone)

        assertEquals(1, result.markedMissed)
        val logs = logRepository.getLogsSince(0L)
        assertEquals(1, logs.size)
        assertEquals(FeedingStatus.MISSED, logs.single().status)
        assertEquals(
            millisOf(LocalDateTime.of(today, LocalTime.of(18, 0))),
            logs.single().plannedAt,
        )
    }

    @Test
    fun `late log consumes the missed row instead of duplicating it`() = runBlocking {
        val scheduleId = seedBellaAndDailyDinner()
        reconcile(now, zone)

        val yesterdayMillis = millisOf(LocalDateTime.of(yesterday, LocalTime.of(18, 0)))
        val missedRow = requireNotNull(logRepository.getLogForOccurrence(scheduleId, yesterdayMillis))
        assertEquals(FeedingStatus.MISSED, missedRow.status)

        val logId = logFeed(
            LogFeedRequest(
                scheduleId = scheduleId,
                petId = petId,
                status = FeedingStatus.FED,
                at = LocalDateTime.of(yesterday, LocalTime.of(18, 45)),
            ),
        )

        // The MISSED row was converted in place — no duplicate FED row.
        assertEquals(missedRow.id, logId)
        assertEquals(8, logRepository.getLogsSince(0L).size)
        val converted = logRepository.getLogForOccurrence(scheduleId, yesterdayMillis)
        assertEquals(FeedingStatus.FED, converted?.status)
        assertEquals(
            millisOf(LocalDateTime.of(yesterday, LocalTime.of(18, 45))),
            converted?.actualAt,
        )
    }
}
