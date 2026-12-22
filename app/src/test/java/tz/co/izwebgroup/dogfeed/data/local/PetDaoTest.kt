package tz.co.izwebgroup.dogfeed.data.local

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class PetDaoTest : BaseDaoTest() {

    @Test
    fun `inserts and observes pets sorted by name`() = runBlocking {
        petDao.insert(Pet(name = "Max", photoUri = null, notes = null))
        petDao.insert(Pet(name = "bella", photoUri = "content://pets/2", notes = "old dog"))

        val pets = petDao.observeAll().first()
        assertEquals(listOf("bella", "Max"), pets.map { it.name })
        assertEquals("content://pets/2", pets[0].photoUri)
    }

    @Test
    fun `getById returns null for unknown pet`() = runBlocking {
        assertNull(petDao.getById(404))
    }

    @Test
    fun `deleting a pet cascades its schedules and logs`() = runBlocking {
        val petId = petDao.insert(Pet(name = "Bella", photoUri = null, notes = null))
        val scheduleId = scheduleDao.insert(
            FeedingSchedule(
                petId = petId,
                timeOfDay = LocalTime.of(8, 0),
                repeatDays = 0b0011111, // every day
                portionGrams = 180,
                foodType = FoodType.DRY,
            )
        )
        logDao.insert(
            FeedingLog(
                scheduleId = scheduleId,
                petId = petId,
                plannedAt = 1_700_000_000_000,
                actualAt = null,
                status = FeedingStatus.FED,
                note = null,
            )
        )
        assertEquals(1, logDao.countForPet(petId))

        petDao.delete(Pet(id = petId, name = "Bella", photoUri = null, notes = null))

        assertTrue(scheduleDao.observeForPet(petId).first().isEmpty())
        assertEquals(0, logDao.countForPet(petId))
    }

    @Test
    fun `deleting a schedule keeps its logs with null scheduleId`() = runBlocking {
        val petId = petDao.insert(Pet(name = "Max", photoUri = null, notes = null))
        val scheduleId = scheduleDao.insert(
            FeedingSchedule(
                petId = petId,
                timeOfDay = LocalTime.of(18, 0),
                repeatDays = 1 shl (DayOfWeek.MONDAY.value % 7),
                portionGrams = 120,
                foodType = FoodType.WET,
            )
        )
        logDao.insert(
            FeedingLog(
                scheduleId = scheduleId,
                petId = petId,
                plannedAt = 1_700_000_000_000,
                actualAt = 1_700_000_360_000,
                status = FeedingStatus.LATE,
                note = "traffic",
            )
        )

        val schedule = scheduleDao.observeForPet(petId).first().single()
        scheduleDao.delete(schedule)

        assertEquals(1, logDao.countForPet(petId))
        val timeline = logDao.observeTimeline(
            dayStartMillis = 1_699_999_999_000,
            dayEndMillis = 1_700_000_001_000,
        ).first()
        val entry = timeline.single()
        assertNotNull(entry.log)
        assertNull(entry.log.scheduleId)
        assertNull(entry.scheduleTimeOfDay)
        assertEquals("Max", entry.petName)
    }
}
