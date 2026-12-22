package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.domain.usecase.ToggleSchedule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToggleScheduleTest {

    private val scheduleRepository = FakeScheduleRepository()
    private val reminderScheduler = FakeReminderScheduler()
    private val toggleSchedule = ToggleSchedule(scheduleRepository, reminderScheduler)

    @Test
    fun `disabling a schedule updates the repository and re-arms reminders`() = runBlocking {
        scheduleRepository.seed(schedule(id = 7L, enabled = true))

        toggleSchedule(scheduleId = 7L, enabled = false)

        assertEquals(listOf(7L to false), scheduleRepository.enabledCalls)
        assertEquals(listOf(7L), reminderScheduler.rescheduleCalls)
        assertFalse(scheduleRepository.getSchedule(7L)!!.enabled)
    }

    @Test
    fun `enabling a schedule updates the repository and re-arms reminders`() = runBlocking {
        scheduleRepository.seed(schedule(id = 7L, enabled = false))

        toggleSchedule(scheduleId = 7L, enabled = true)

        assertEquals(listOf(7L to true), scheduleRepository.enabledCalls)
        assertEquals(listOf(7L), reminderScheduler.rescheduleCalls)
        assertTrue(scheduleRepository.getSchedule(7L)!!.enabled)
    }

    @Test
    fun `toggling an unknown schedule still asks for a reschedule`() = runBlocking {
        toggleSchedule(scheduleId = 404L, enabled = false)

        assertEquals(listOf(404L to false), scheduleRepository.enabledCalls)
        assertEquals(listOf(404L), reminderScheduler.rescheduleCalls)
    }
}
