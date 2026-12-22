package tz.co.izwebgroup.dogfeed.data.local

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleDaoTest : BaseDaoTest() {

    private suspend fun newPet(name: String = "Bella"): Long =
        petDao.insert(Pet(name = name, photoUri = null, notes = null))

    private fun schedule(
        petId: Long,
        time: LocalTime,
        days: Int,
        enabled: Boolean = true,
    ): FeedingSchedule = FeedingSchedule(
        petId = petId,
        timeOfDay = time,
        repeatDays = days,
        portionGrams = 180,
        foodType = FoodType.DRY,
        enabled = enabled,
    )

    /** Bitmask helper: bit 0 = Sunday ... bit 6 = Saturday (matches strftime('%w')). */
    private fun daysOf(vararg dow: DayOfWeek): Int =
        dow.fold(0) { mask, day -> mask or (1 shl (day.value % 7)) }

    private fun epochSec(date: LocalDate, time: LocalTime = LocalTime.MIDNIGHT): Long =
        ZonedDateTime.of(date, time, ZoneId.systemDefault()).toEpochSecond()

    // Fixed calendar the tests below reason about (TZ=UTC):
    // 2026-12-16 Wed, 2026-12-19 Sat, 2026-12-20 Sun, 2026-12-21 Mon, 2026-12-22 Tue.
    private val wed = LocalDate.of(2026, 12, 16)
    private val sat = LocalDate.of(2026, 12, 19)
    private val sun = LocalDate.of(2026, 12, 20)
    private val mon = LocalDate.of(2026, 12, 21)

    private fun assertCalendarIsSane() {
        assertEquals(DayOfWeek.WEDNESDAY, wed.dayOfWeek)
        assertEquals(DayOfWeek.SATURDAY, sat.dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, sun.dayOfWeek)
        assertEquals(DayOfWeek.MONDAY, mon.dayOfWeek)
    }

    @Test
    fun `observeForPet is ordered by time of day`() = runBlocking {
        assertCalendarIsSane()
        val petId = newPet()
        scheduleDao.insert(schedule(petId, LocalTime.of(18, 0), 0b0011111))
        scheduleDao.insert(schedule(petId, LocalTime.of(7, 30), 0b0011111))

        val schedules = scheduleDao.observeForPet(petId).first()
        assertEquals(listOf(LocalTime.of(7, 30), LocalTime.of(18, 0)), schedules.map { it.timeOfDay })
    }

    @Test
    fun `observeEnabled excludes disabled schedules`() = runBlocking {
        val petId = newPet()
        scheduleDao.insert(schedule(petId, LocalTime.of(8, 0), 0b0011111, enabled = false))
        scheduleDao.insert(schedule(petId, LocalTime.of(9, 0), 0b0011111))

        assertEquals(1, scheduleDao.observeEnabled().first().size)
    }

    @Test
    fun `setEnabled toggles a schedule`() = runBlocking {
        val petId = newPet()
        val id = scheduleDao.insert(schedule(petId, LocalTime.of(8, 0), 0b0011111))

        scheduleDao.setEnabled(id, enabled = false)
        assertTrue(scheduleDao.observeEnabled().first().isEmpty())
        scheduleDao.setEnabled(id, enabled = true)
        assertEquals(1, scheduleDao.observeEnabled().first().size)
    }

    @Test
    fun `next feed prefers a later feeding today over an earlier one tomorrow`() = runBlocking {
        assertCalendarIsSane()
        val petId = newPet()
        val daily08 = scheduleDao.insert(schedule(petId, LocalTime.of(8, 0), 0b0011111))
        val wedFri09 = scheduleDao.insert(
            schedule(petId, LocalTime.of(9, 0), daysOf(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        )

        // 08:30 Wednesday: the 09:00 Wed feeding is still ahead; tomorrow's 08:00 is not first.
        val next = scheduleDao.observeNextFeed(epochSec(wed, LocalTime.of(8, 30))).first()
        assertEquals(wedFri09, next?.id)

        // 09:30 Wednesday: today is done; the next 08:00 daily feeding is tomorrow.
        val afterNine = scheduleDao.observeNextFeed(epochSec(wed, LocalTime.of(9, 30))).first()
        assertEquals(daily08, afterNine?.id)
    }

    @Test
    fun `next feed crosses week boundaries for weekly schedules`() = runBlocking {
        assertCalendarIsSane()
        val petId = newPet()
        val mon09 = scheduleDao.insert(schedule(petId, LocalTime.of(9, 0), daysOf(DayOfWeek.MONDAY)))

        // Sunday noon: next Monday 09:00 is tomorrow.
        assertEquals(mon09, scheduleDao.observeNextFeed(epochSec(sun, LocalTime.of(12, 0))).first()?.id)

        // Monday 08:00: later the same day.
        assertEquals(mon09, scheduleDao.observeNextFeed(epochSec(mon, LocalTime.of(8, 0))).first()?.id)

        // Monday noon: today's occurrence has passed and the following Monday is
        // beyond the 7-day window, so there is no upcoming feed.
        assertNull(scheduleDao.observeNextFeed(epochSec(mon, LocalTime.of(12, 0))).first())
    }

    @Test
    fun `next feed handles midnight crossing`() = runBlocking {
        assertCalendarIsSane()
        val petId = newPet()
        val midnight = scheduleDao.insert(schedule(petId, LocalTime.MIDNIGHT, 0b0011111))
        val late23 = scheduleDao.insert(schedule(petId, LocalTime.of(23, 0), 0b0011111))

        // 22:00 Monday: 23:00 today comes before tomorrow's midnight.
        assertEquals(late23, scheduleDao.observeNextFeed(epochSec(mon, LocalTime.of(22, 0))).first()?.id)

        // 23:30 Monday: both of today's times passed; next is Tuesday 00:00.
        assertEquals(midnight, scheduleDao.observeNextFeed(epochSec(mon, LocalTime.of(23, 30))).first()?.id)

        // 00:30 Tuesday: both of today's times are still ahead — Tuesday 23:00
        // comes before Wednesday 00:00, so the 23:00 schedule wins again.
        val tue = mon.plusDays(1)
        assertEquals(late23, scheduleDao.observeNextFeed(epochSec(tue, LocalTime.of(0, 30))).first()?.id)
    }

    @Test
    fun `next feed is sunday-bit aware`() = runBlocking {
        assertCalendarIsSane()
        val petId = newPet()
        val sun10 = scheduleDao.insert(schedule(petId, LocalTime.of(10, 0), daysOf(DayOfWeek.SUNDAY)))

        // Saturday noon: tomorrow is Sunday, so bit 0 must match at offset 1.
        assertEquals(sun10, scheduleDao.observeNextFeed(epochSec(sat, LocalTime.of(12, 0))).first()?.id)

        // Sunday noon: today's 10:00 passed; next Sunday is out of the 7-day window.
        assertNull(scheduleDao.observeNextFeed(epochSec(sun, LocalTime.of(12, 0))).first())
    }

    @Test
    fun `next feed ignores disabled schedules`() = runBlocking {
        assertCalendarIsSane()
        val petId = newPet()
        scheduleDao.insert(schedule(petId, LocalTime.of(8, 0), 0b0011111, enabled = false))
        val enabled = scheduleDao.insert(schedule(petId, LocalTime.of(12, 0), 0b0011111))

        assertEquals(enabled, scheduleDao.observeNextFeed(epochSec(mon, LocalTime.of(9, 0))).first()?.id)
    }

    @Test
    fun `next feed returns null when every schedule is disabled`() = runBlocking {
        assertCalendarIsSane()
        val petId = newPet()
        scheduleDao.insert(schedule(petId, LocalTime.of(8, 0), 0b0011111, enabled = false))
        assertNull(scheduleDao.observeNextFeed(epochSec(mon, LocalTime.of(9, 0))).first())
    }

    @Test
    fun `next feed returns null when there are no schedules`() = runBlocking {
        assertNull(scheduleDao.observeNextFeed(epochSec(mon, LocalTime.of(9, 0))).first())
    }
}
