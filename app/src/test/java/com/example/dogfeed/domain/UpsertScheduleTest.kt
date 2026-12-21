package com.example.dogfeed.domain

import com.example.dogfeed.domain.usecase.UpsertSchedule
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
}
