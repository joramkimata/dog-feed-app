package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.domain.usecase.UpsertSchedule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class UpsertScheduleTest {

    private val scheduleRepository = FakeScheduleRepository()
    private val reminderScheduler = FakeReminderScheduler()
    private val upsertSchedule = UpsertSchedule(scheduleRepository, reminderScheduler)

    @Test
    fun `inserting a new schedule returns its id and reschedules it`() = runBlocking {
        val newSchedule = schedule(
            id = 0L, // insert
            petId = 1L,
            timeOfDay = LocalTime.of(18, 30),
        )

        val id = upsertSchedule(newSchedule)

        assertEquals(1L, id)
        assertEquals(listOf(id), reminderScheduler.rescheduleCalls)
        assertEquals(LocalTime.of(18, 30), scheduleRepository.getSchedule(id)?.timeOfDay)
    }

    @Test
    fun `updating an existing schedule returns its id and reschedules it`() = runBlocking {
        scheduleRepository.seed(schedule(id = 7L, timeOfDay = LocalTime.of(8, 0)))

        val id = upsertSchedule(
            schedule(id = 7L, timeOfDay = LocalTime.of(9, 15)),
        )

        assertEquals(7L, id)
        assertEquals(listOf(7L), reminderScheduler.rescheduleCalls)
        assertEquals(LocalTime.of(9, 15), scheduleRepository.getSchedule(7L)?.timeOfDay)
    }

    // --- createdAt ownership (TASK-14) ----------------------------------------

    @Test
    fun `inserting stamps createdAt with now`() = runBlocking {
        val id = upsertSchedule(
            schedule(id = 0L, timeOfDay = LocalTime.of(18, 30)),
            nowMillis = 1_700_000_000_000L,
        )

        assertEquals(1_700_000_000_000L, scheduleRepository.getSchedule(id)?.createdAt)
    }

    @Test
    fun `updating preserves the stored createdAt`() = runBlocking {
        scheduleRepository.seed(
            schedule(id = 7L, timeOfDay = LocalTime.of(8, 0), createdAt = 42L),
        )

        // The editor rebuilds the entity from form state and passes the 0
        // default; the stored stamp must survive the edit untouched.
        val id = upsertSchedule(
            schedule(id = 7L, timeOfDay = LocalTime.of(9, 15)),
            nowMillis = 999L,
        )

        assertEquals(7L, id)
        assertEquals(42L, scheduleRepository.getSchedule(7L)?.createdAt)
    }
}
