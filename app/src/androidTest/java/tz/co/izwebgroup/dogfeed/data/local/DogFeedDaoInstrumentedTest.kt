package tz.co.izwebgroup.dogfeed.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * TASK-19: the DAO contracts exercised against **real Room on a device** —
 * the unit suite (Robolectric) proves the same SQL, but only instrumentation
 * proves the shipped Room/SQLite stack (version, migrations registration,
 * foreign-key pragma, WAL) behaves identically.
 *
 * Each test gets a fresh file-backed database (the app's real builder path,
 * [Room.databaseBuilder] with both production migrations registered) that is
 * deleted before and after, so tests are order-independent.
 */
@RunWith(AndroidJUnit4::class)
class DogFeedDaoInstrumentedTest {

    private lateinit var context: android.content.Context
    private lateinit var db: DogFeedDatabase

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(DbName)
        db = Room
            .databaseBuilder(context, DogFeedDatabase::class.java, DbName)
            .addMigrations(DogFeedDatabase.MIGRATION_1_2, DogFeedDatabase.MIGRATION_2_3)
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(DbName)
    }

    // ---- Fixtures -------------------------------------------------------

    private suspend fun seedPet(name: String = "Bella"): Long =
        db.petDao().insert(Pet(name = name, photoUri = null, notes = null))

    private suspend fun seedSchedule(
        petId: Long,
        timeOfDay: LocalTime,
        repeatDays: Int = ALL_DAYS,
        portionGrams: Int = 180,
        foodType: FoodType = FoodType.DRY,
        enabled: Boolean = true,
        notes: String? = null,
    ): Long = db.scheduleDao().insert(
        FeedingSchedule(
            petId = petId,
            timeOfDay = timeOfDay,
            repeatDays = repeatDays,
            portionGrams = portionGrams,
            foodType = foodType,
            enabled = enabled,
            notes = notes,
        ),
    )

    private suspend fun seedLog(
        petId: Long,
        scheduleId: Long?,
        plannedAt: Long,
        status: FeedingStatus,
        actualAt: Long? = null,
    ): Long = db.logDao().insert(
        FeedingLog(
            scheduleId = scheduleId,
            petId = petId,
            plannedAt = plannedAt,
            actualAt = actualAt,
            status = status,
            note = null,
        ),
    )

    private suspend fun dayBounds(day: LocalDate): Pair<Long, Long> {
        fun start(d: LocalDate) =
            ZonedDateTime.of(d, LocalTime.MIDNIGHT, ZoneId.systemDefault()).toInstant().toEpochMilli()
        return start(day) to start(day.plusDays(1))
    }

    private suspend fun millisAt(day: LocalDate, time: LocalTime): Long =
        ZonedDateTime.of(day, time, ZoneId.systemDefault()).toInstant().toEpochMilli()

    // ---- Schedule CRUD --------------------------------------------------

    @Test
    fun scheduleCrudRoundTripsThroughRealRoom() = runBlocking {
        val petId = seedPet()
        val scheduleId = seedSchedule(
            petId = petId,
            timeOfDay = LocalTime.of(7, 30),
            notes = "soak it",
        )

        val stored = db.scheduleDao().getById(scheduleId)
        assertNotNull("inserted schedule must be readable by id", stored)
        assertEquals(petId, stored!!.petId)
        assertEquals(LocalTime.of(7, 30), stored.timeOfDay)
        assertEquals("soak it", stored.notes)
        assertEquals("DAO insert keeps the entity's default sentinel", 0L, stored.createdAt)
        assertTrue(stored.enabled)

        // Update replaces the row wholesale.
        db.scheduleDao().update(
            stored.copy(portionGrams = 200, enabled = false, notes = null, createdAt = 999L),
        )
        val updated = db.scheduleDao().getById(scheduleId)!!
        assertEquals(200, updated.portionGrams)
        assertFalse(updated.enabled)
        assertNull(updated.notes)
        assertEquals(999L, updated.createdAt)

        // observeForPet sees the (single) schedule of that pet.
        val forPet = db.scheduleDao().observeForPet(petId).first()
        assertEquals(1, forPet.size)
        assertEquals(scheduleId, forPet.single().id)

        // setEnabled flips only the flag.
        db.scheduleDao().setEnabled(scheduleId, true)
        assertTrue(db.scheduleDao().getById(scheduleId)!!.enabled)

        // Delete removes the row.
        db.scheduleDao().delete(db.scheduleDao().getById(scheduleId)!!)
        assertNull(db.scheduleDao().getById(scheduleId))
    }

    @Test
    fun observeFlowsFilterAndOrderSchedules() = runBlocking {
        val petId = seedPet()
        seedSchedule(petId, LocalTime.of(18, 0))
        seedSchedule(petId, LocalTime.of(7, 0))
        seedSchedule(petId, LocalTime.of(12, 0), enabled = false)

        // observeAll orders by timeOfDay ASC regardless of insert order.
        val all = db.scheduleDao().observeAll().first()
        assertEquals(3, all.size)
        assertEquals(LocalTime.of(7, 0), all[0].timeOfDay)
        assertEquals(LocalTime.of(12, 0), all[1].timeOfDay)
        assertEquals(LocalTime.of(18, 0), all[2].timeOfDay)

        val enabled = db.scheduleDao().observeEnabled().first()
        assertEquals("disabled schedules are excluded", 2, enabled.size)
        assertTrue(enabled.none { !it.enabled })
        assertEquals(
            setOf(all[0].id, all[2].id),
            enabled.map { it.id }.toSet(),
        )

        val forPet = db.scheduleDao().observeForPet(petId).first()
        assertEquals("observeForPet sees every schedule of the pet", all.map { it.id }.toSet(), forPet.map { it.id }.toSet())
    }

    // ---- Foreign-key behaviour ------------------------------------------

    @Test
    fun deletingPetCascadesToSchedulesAndLogs() = runBlocking {
        val petId = seedPet("Max")
        val scheduleId = seedSchedule(petId, LocalTime.of(7, 0))
        val plannedAt = millisAt(LocalDate.now(), LocalTime.of(7, 0))
        val logId = seedLog(petId, scheduleId, plannedAt, FeedingStatus.FED, plannedAt + 60_000)

        db.petDao().delete(db.petDao().getById(petId)!!)

        assertNull("schedule must cascade with the pet", db.scheduleDao().getById(scheduleId))
        assertNull("log must cascade with the pet", db.logDao().getLogsSince(0, null).firstOrNull { it.id == logId })
        assertEquals(0, db.logDao().countForPet(petId))
    }

    @Test
    fun deletingScheduleKeepsItsLogsWithNullScheduleId() = runBlocking {
        val petId = seedPet()
        val scheduleId = seedSchedule(petId, LocalTime.of(18, 0))
        val plannedAt = millisAt(LocalDate.now(), LocalTime.of(18, 0))
        val logId = seedLog(petId, scheduleId, plannedAt, FeedingStatus.MISSED)

        db.scheduleDao().delete(db.scheduleDao().getById(scheduleId)!!)

        val surviving = db.logDao().getLogsSince(0, petId).single()
        assertEquals(logId, surviving.id)
        assertNull("FK SET NULL must keep the history row, detached from the schedule", surviving.scheduleId)
        assertEquals(petId, surviving.petId)
        assertEquals(FeedingStatus.MISSED, surviving.status)
    }

    @Test
    fun deletingPetNotifiesScheduleAndTimelineObservers() = runBlocking {
        // The repositories (and therefore every screen) are Room-flow driven;
        // a cascade delete must invalidate the observed tables, not just the
        // pets table, or the UI would keep showing dead rows.
        val petId = seedPet()
        val scheduleId = seedSchedule(petId, LocalTime.of(7, 0))
        val (dayStart, dayEnd) = dayBounds(LocalDate.now())
        seedLog(petId, scheduleId, millisAt(LocalDate.now(), LocalTime.of(7, 0)), FeedingStatus.FED)

        val schedules = db.scheduleDao().observeAll()
        val timeline = db.logDao().observeTimeline(dayStart, dayEnd)
        assertEquals(1, schedules.first().size)
        assertEquals(1, timeline.first().size)

        db.petDao().delete(db.petDao().getById(petId)!!)

        assertTrue("schedule observer must see the cascade", schedules.first().isEmpty())
        assertTrue("timeline observer must see the cascade", timeline.first().isEmpty())
    }

    // ---- Feeding logs ----------------------------------------------------

    @Test
    fun timelineQueryJoinsPetAndSchedule() = runBlocking {
        val petId = seedPet()
        val scheduleId = seedSchedule(petId, LocalTime.of(7, 30), portionGrams = 150, foodType = FoodType.WET)
        val plannedAt = millisAt(LocalDate.now(), LocalTime.of(7, 30))
        val logId = seedLog(petId, scheduleId, plannedAt, FeedingStatus.LATE, plannedAt + 15 * 60_000)

        val (dayStart, dayEnd) = dayBounds(LocalDate.now())
        val entries = db.logDao().observeTimeline(dayStart, dayEnd).first()

        assertEquals(1, entries.size)
        val entry = entries.single()
        assertEquals(logId, entry.log.id)
        assertEquals(scheduleId, entry.log.scheduleId)
        assertEquals("Bella", entry.petName)
        assertNull(entry.petPhotoUri)
        assertEquals(LocalTime.of(7, 30), entry.scheduleTimeOfDay)
        assertEquals(150, entry.schedulePortionGrams)
        assertEquals(FoodType.WET, entry.scheduleFoodType)
        assertEquals(FeedingStatus.LATE, entry.log.status)
        assertEquals(plannedAt + 15 * 60_000, entry.log.actualAt)
    }

    @Test
    fun timelineQueryExcludesNeighbouringDays() = runBlocking {
        val petId = seedPet()
        val today = LocalDate.now()
        seedLog(petId, null, millisAt(today, LocalTime.of(7, 0)), FeedingStatus.FED)
        seedLog(petId, null, millisAt(today.plusDays(1), LocalTime.of(7, 0)), FeedingStatus.FED)
        seedLog(petId, null, millisAt(today.minusDays(1), LocalTime.of(7, 0)), FeedingStatus.FED)

        val (dayStart, dayEnd) = dayBounds(today)
        val entries = db.logDao().observeTimeline(dayStart, dayEnd).first()

        assertEquals("only today's logs belong to today's timeline", 1, entries.size)
        assertEquals(millisAt(today, LocalTime.of(7, 0)), entries.single().log.plannedAt)
    }

    @Test
    fun logLookupQueriesCoverOccurrenceCountAndSince() = runBlocking {
        val petId = seedPet()
        val otherPetId = seedPet("Max")
        val scheduleId = seedSchedule(petId, LocalTime.of(18, 0))
        val plannedAt = millisAt(LocalDate.now(), LocalTime.of(18, 0))
        val logId = seedLog(petId, scheduleId, plannedAt, FeedingStatus.FED, plannedAt)

        val occurrence = db.logDao().getLogForOccurrence(scheduleId, plannedAt)
        assertNotNull(occurrence)
        assertEquals(logId, occurrence!!.id)
        assertNull(
            "a different plannedAt is a different occurrence",
            db.logDao().getLogForOccurrence(scheduleId, plannedAt + 1),
        )
        assertNull(
            "an unrelated schedule has no row for the occurrence",
            db.logDao().getLogForOccurrence(scheduleId + 123, plannedAt),
        )

        assertEquals(1, db.logDao().countForPet(petId))
        assertEquals(0, db.logDao().countForPet(otherPetId))

        assertEquals(1, db.logDao().getLogsSince(plannedAt - 1_000, null).size)
        assertEquals(0, db.logDao().getLogsSince(plannedAt - 1_000, otherPetId).size)
        assertEquals(0, db.logDao().getLogsSince(plannedAt + 1_000, null).size)
    }

    @Test
    fun markLoggedRewritesStatusAndActualAt() = runBlocking {
        val petId = seedPet()
        val scheduleId = seedSchedule(petId, LocalTime.of(18, 0))
        val plannedAt = millisAt(LocalDate.now(), LocalTime.of(18, 0))
        val logId = seedLog(petId, scheduleId, plannedAt, FeedingStatus.MISSED)

        db.logDao().markLogged(logId, FeedingStatus.LATE, plannedAt + 3_600_000)

        val row = db.logDao().getLogForOccurrence(scheduleId, plannedAt)!!
        assertEquals(FeedingStatus.LATE, row.status)
        assertEquals(plannedAt + 3_600_000, row.actualAt)

        // A SKIPPED correction clears the actual time again.
        db.logDao().markLogged(logId, FeedingStatus.SKIPPED, null)
        val skipped = db.logDao().getLogForOccurrence(scheduleId, plannedAt)!!
        assertEquals(FeedingStatus.SKIPPED, skipped.status)
        assertNull(skipped.actualAt)
    }

    // ---- Next-feed query --------------------------------------------------

    @Test
    fun nextFeedPrefersEarliestEnabledOccurrence() = runBlocking {
        val petId = seedPet()
        // Fixed instant: Wednesday 2026-12-23 10:00 local wall time. The query
        // derives weekday/second-of-day from the epoch, so any instant works;
        // building it from the system zone keeps the wall clock identical to
        // what the 'localtime' modifiers see.
        val now = LocalDate.of(2026, 12, 23).atTime(10, 0)
        val nowEpochSec = now.atZone(ZoneId.systemDefault()).toEpochSecond()
        assertEquals(DayOfWeek.WEDNESDAY, now.dayOfWeek)

        // Fires tomorrow (today's 05:00 already passed) — but disabled, so it
        // must never win even though it would be the earliest.
        seedSchedule(petId, LocalTime.of(5, 0), enabled = false)
        // Weekdays only, 06:00: today's passed, next is Thursday 06:00.
        val weekdayOnly = seedSchedule(petId, LocalTime.of(6, 0), repeatDays = WEEKDAYS)
        // Daily 18:00: still ahead today → the earliest occurrence overall.
        val dinner = seedSchedule(petId, LocalTime.of(18, 0))

        val winner = db.scheduleDao().observeNextFeed(nowEpochSec).first()
        assertEquals("today's 18:00 beats tomorrow's 06:00", dinner, winner?.id)

        // After 18:00 today's dinner is consumed; Thursday 06:00 wins over
        // tomorrow's 18:00, and the disabled 05:00 schedule never surfaces.
        val afterDinner = now.plusHours(9).atZone(ZoneId.systemDefault()).toEpochSecond() // 19:00
        val eveningWinner = db.scheduleDao().observeNextFeed(afterDinner).first()
        assertEquals(weekdayOnly, eveningWinner?.id)
    }

    @Test
    fun nextFeedRespectsWeekdayBits() = runBlocking {
        val petId = seedPet()
        // Wednesday 2026-12-23 10:00 again.
        val now = LocalDate.of(2026, 12, 23).atTime(10, 0)
        val nowEpochSec = now.atZone(ZoneId.systemDefault()).toEpochSecond()

        // Sunday-only (bit 0) at 12:00 → next is 2026-12-27.
        seedSchedule(petId, LocalTime.of(12, 0), repeatDays = SUNDAY_ONLY)
        // Saturday-only (bit 6) at 09:00 → next is 2026-12-26, earlier.
        val saturday = seedSchedule(petId, LocalTime.of(9, 0), repeatDays = SATURDAY_ONLY)

        val winner = db.scheduleDao().observeNextFeed(nowEpochSec).first()
        assertEquals(
            "Saturday's 09:00 (Dec 26) is sooner than Sunday's 12:00 (Dec 27)",
            saturday,
            winner?.id,
        )
    }

    @Test
    fun nextFeedIsNullWhenNothingIsEnabledOrScheduled() = runBlocking {
        val petId = seedPet()
        val nowEpochSec = LocalDate.of(2026, 12, 23)
            .atTime(10, 0)
            .atZone(ZoneId.systemDefault())
            .toEpochSecond()

        // repeatDays = 0 can never match any weekday bit.
        seedSchedule(petId, LocalTime.of(8, 0), repeatDays = 0)
        seedSchedule(petId, LocalTime.of(9, 0), enabled = false)

        assertNull(db.scheduleDao().observeNextFeed(nowEpochSec).first())
    }

    private companion object {
        const val DbName = "t19-dao-test.db"
        const val ALL_DAYS = 0x7F
        const val WEEKDAYS = 0b0111110 // Mon(1)..Fri(5)
        const val SATURDAY_ONLY = 0b1000000 // bit 6
        const val SUNDAY_ONLY = 0b0000001 // bit 0
    }
}
