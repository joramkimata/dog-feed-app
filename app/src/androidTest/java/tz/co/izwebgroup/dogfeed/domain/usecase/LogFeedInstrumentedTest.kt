package tz.co.izwebgroup.dogfeed.domain.usecase

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import tz.co.izwebgroup.dogfeed.data.local.DogFeedDatabase
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.repository.DefaultLogRepository
import tz.co.izwebgroup.dogfeed.data.repository.DefaultScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.ReminderScheduler
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * TASK-19: [LogFeed]'s MISSED-row conversion path against **real Room**.
 *
 * The unit suite covers this with fake repositories; on-device it proves the
 * real queries that feed the branch (`getLogForOccurrence` equality on
 * `plannedAt` millis produced by the LocalTime converter + epoch math) actually
 * find the row the reconcile pass wrote, so a late "fed" click converts the
 * MISSED row instead of leaving a duplicate MISSED + FED pair.
 */
@RunWith(AndroidJUnit4::class)
class LogFeedInstrumentedTest {

    private lateinit var context: android.content.Context
    private lateinit var db: DogFeedDatabase
    private lateinit var logFeed: LogFeed
    private lateinit var reminderScheduler: RecordingReminderScheduler

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(DbName)
        db = Room
            .databaseBuilder(context, DogFeedDatabase::class.java, DbName)
            .addMigrations(DogFeedDatabase.MIGRATION_1_2, DogFeedDatabase.MIGRATION_2_3)
            .build()
        val logRepository = DefaultLogRepository(db.logDao())
        val scheduleRepository = DefaultScheduleRepository(db.scheduleDao())
        reminderScheduler = RecordingReminderScheduler()
        logFeed = LogFeed(logRepository, scheduleRepository, reminderScheduler)
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(DbName)
    }

    private companion object {
        const val DbName = "t19-logfeed-test.db"
    }

    /** The one side effect LogFeed has; recording it proves the branch was taken. */
    private class RecordingReminderScheduler : ReminderScheduler {
        val onFeedLoggedCalls = mutableListOf<Long?>()
        override suspend fun rescheduleAll() = Unit
        override suspend fun reschedule(scheduleId: Long) = Unit
        override suspend fun onFeedLogged(scheduleId: Long?) {
            onFeedLoggedCalls += scheduleId
        }

        override suspend fun snooze(scheduleId: Long) = Unit
    }

    private suspend fun seedPet(name: String = "Bella"): Long =
        db.petDao().insert(Pet(name = name, photoUri = null, notes = null))

    private suspend fun seedSchedule(petId: Long, timeOfDay: LocalTime): Long =
        db.scheduleDao().insert(
            FeedingSchedule(
                petId = petId,
                timeOfDay = timeOfDay,
                repeatDays = 0x7F,
                portionGrams = 180,
                foodType = FoodType.DRY,
            ),
        )

    private fun millisOf(dateTime: LocalDateTime): Long =
        dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    // ---- Tests -----------------------------------------------------------

    @Test
    fun loggingALateMealConvertsTheExistingMissedRow() = runBlocking {
        val petId = seedPet()
        val scheduleId = seedSchedule(petId, LocalTime.of(18, 0))
        val planned = LocalDate.now().atTime(18, 0)
        val plannedMillis = millisOf(planned)

        // The reconcile pass (T2.4) wrote a MISSED row for this occurrence.
        val missedId = db.logDao().insert(
            FeedingLog(
                scheduleId = scheduleId,
                petId = petId,
                plannedAt = plannedMillis,
                actualAt = null,
                status = FeedingStatus.MISSED,
                note = null,
            ),
        )

        // User taps "Log fed" two hours later.
        val loggedAt = planned.plusHours(2)
        val resultId = logFeed(
            LogFeedRequest(
                scheduleId = scheduleId,
                petId = petId,
                status = FeedingStatus.FED,
                at = loggedAt,
            ),
        )

        assertEquals("the MISSED row must be converted, not duplicated", missedId, resultId)
        val rows = db.logDao().getLogsSince(0, petId)
        assertEquals("exactly one log for the occurrence", 1, rows.size)
        val row = rows.single()
        assertEquals(FeedingStatus.FED, row.status)
        assertEquals("actualAt is stamped for FED", millisOf(loggedAt), row.actualAt)
        assertEquals(scheduleId, row.scheduleId)
        assertEquals("the schedule's alarm must be cancelled", listOf<Long?>(scheduleId), reminderScheduler.onFeedLoggedCalls)
    }

    @Test
    fun loggingLateCanAlsoConvertToSkipped() = runBlocking {
        val petId = seedPet()
        val scheduleId = seedSchedule(petId, LocalTime.of(7, 30))
        val planned = LocalDate.now().atTime(7, 30)
        val missedId = db.logDao().insert(
            FeedingLog(
                scheduleId = scheduleId,
                petId = petId,
                plannedAt = millisOf(planned),
                actualAt = null,
                status = FeedingStatus.MISSED,
                note = null,
            ),
        )

        val resultId = logFeed(
            LogFeedRequest(
                scheduleId = scheduleId,
                petId = petId,
                status = FeedingStatus.SKIPPED,
                at = planned.plusMinutes(30),
            ),
        )

        assertEquals(missedId, resultId)
        val row = db.logDao().getLogsSince(0, petId).single()
        assertEquals(FeedingStatus.SKIPPED, row.status)
        assertNull("SKIPPED carries no actual time", row.actualAt)
    }

    @Test
    fun onlyMissedRowsConvertResolvedOccurrencesStillInsert() = runBlocking {
        // Pins the boundary of the conversion branch: only MISSED rows are
        // consumed; re-logging an already-FED occurrence inserts another row
        // (the quick-log path via logId is the supported way to correct it).
        val petId = seedPet()
        val scheduleId = seedSchedule(petId, LocalTime.of(12, 0))
        val planned = LocalDate.now().atTime(12, 0)
        db.logDao().insert(
            FeedingLog(
                scheduleId = scheduleId,
                petId = petId,
                plannedAt = millisOf(planned),
                actualAt = millisOf(planned),
                status = FeedingStatus.FED,
                note = null,
            ),
        )

        logFeed(
            LogFeedRequest(
                scheduleId = scheduleId,
                petId = petId,
                status = FeedingStatus.FED,
                at = planned.plusMinutes(5),
            ),
        )

        val rows = db.logDao().getLogsSince(0, petId)
        assertEquals(2, rows.size)
        assertEquals(
            "the original row stays untouched",
            listOf(FeedingStatus.FED, FeedingStatus.FED),
            rows.map { it.status },
        )
    }

    @Test
    fun quickLogByIdUpdatesInPlaceAndSkipsOccurrenceLookup() = runBlocking {
        val petId = seedPet()
        val scheduleId = seedSchedule(petId, LocalTime.of(18, 0))
        val planned = LocalDate.now().atTime(18, 0)
        val logId = db.logDao().insert(
            FeedingLog(
                scheduleId = scheduleId,
                petId = petId,
                plannedAt = millisOf(planned),
                actualAt = null,
                status = FeedingStatus.MISSED,
                note = null,
            ),
        )

        val loggedAt = planned.plusMinutes(10)
        val resultId = logFeed(
            LogFeedRequest(
                logId = logId,
                petId = petId,
                status = FeedingStatus.LATE,
                at = loggedAt,
            ),
        )

        assertEquals(logId, resultId)
        val row = db.logDao().getLogsSince(0, petId).single()
        assertEquals("quick-log updates in place, never inserts", 1, db.logDao().getLogsSince(0, petId).size)
        assertEquals(FeedingStatus.LATE, row.status)
        assertEquals(millisOf(loggedAt), row.actualAt)
        assertNotNull(row.scheduleId)
    }

    @Test
    fun adHocLogWithoutScheduleUsesTheRequestPetAndTime() = runBlocking {
        val petId = seedPet("Max")
        val at = LocalDate.now().atTime(15, 45)

        val logId = logFeed(
            LogFeedRequest(
                petId = petId,
                status = FeedingStatus.FED,
                note = "park treat",
                at = at,
            ),
        )

        val row = db.logDao().getLogsSince(0, petId).single()
        assertEquals(logId, row.id)
        assertNull("ad-hoc logs have no schedule", row.scheduleId)
        assertEquals(petId, row.petId)
        assertEquals(millisOf(at), row.plannedAt)
        assertEquals("park treat", row.note)
        assertEquals(listOf<Long?>(null), reminderScheduler.onFeedLoggedCalls)
    }
}
