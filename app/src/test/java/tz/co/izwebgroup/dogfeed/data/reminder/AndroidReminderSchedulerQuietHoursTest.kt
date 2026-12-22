package tz.co.izwebgroup.dogfeed.data.reminder

import android.app.AlarmManager
import android.content.Context
import tz.co.izwebgroup.dogfeed.domain.FakeQuietHoursStore
import tz.co.izwebgroup.dogfeed.domain.FakeScheduleRepository
import tz.co.izwebgroup.dogfeed.domain.QuietHours
import tz.co.izwebgroup.dogfeed.domain.schedule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalTime

/**
 * T3.5 done-when at the alarm layer: a schedule whose feeding time falls
 * inside quiet hours produces no alarm at all, a schedule outside the
 * window is still armed, and turning quiet hours off re-arms it. The
 * Robolectric [ShadowAlarmManager] records exactly what the real
 * AlarmManager would have been asked to fire.
 */
@RunWith(RobolectricTestRunner::class)
class AndroidReminderSchedulerQuietHoursTest {

    private lateinit var context: Context
    private lateinit var scheduleRepository: FakeScheduleRepository
    private lateinit var quietHoursStore: FakeQuietHoursStore
    private lateinit var scheduler: AndroidReminderScheduler
    private lateinit var shadowAlarmManager: ShadowAlarmManager

    private val nightWindow =
        QuietHours(enabled = true, start = LocalTime.of(22, 0), end = LocalTime.of(6, 0))

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        scheduleRepository = FakeScheduleRepository()
        quietHoursStore = FakeQuietHoursStore()
        scheduler = AndroidReminderScheduler(context, scheduleRepository, quietHoursStore)
        shadowAlarmManager = shadowOf(context.getSystemService(AlarmManager::class.java))
    }

    @Test
    fun `quiet schedule gets no alarm`() = runBlocking {
        scheduleRepository.seed(
            schedule(id = 10L, petId = 1L, timeOfDay = LocalTime.of(23, 0)),
        )
        quietHoursStore.set(nightWindow)

        scheduler.rescheduleAll()

        assertEquals(emptyList<Any>(), shadowAlarmManager.scheduledAlarms)
    }

    @Test
    fun `non-quiet schedule is still armed with a future trigger`() = runBlocking {
        scheduleRepository.seed(
            schedule(id = 11L, petId = 1L, timeOfDay = LocalTime.of(18, 0)),
        )
        quietHoursStore.set(nightWindow)

        scheduler.rescheduleAll()

        val alarms = shadowAlarmManager.scheduledAlarms
        assertEquals(1, alarms.size)
        assertTrue(
            "alarm must fire in the future",
            alarms.single().triggerAtMs > System.currentTimeMillis(),
        )
    }

    @Test
    fun `mixed window arms only the non-quiet schedules`() = runBlocking {
        scheduleRepository.seed(
            schedule(id = 10L, petId = 1L, timeOfDay = LocalTime.of(23, 0)), // quiet
            schedule(id = 11L, petId = 1L, timeOfDay = LocalTime.of(18, 0)), // not quiet
        )
        quietHoursStore.set(nightWindow)

        scheduler.rescheduleAll()

        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
    }

    @Test
    fun `reschedule of a quiet schedule leaves no alarm`() = runBlocking {
        scheduleRepository.seed(
            schedule(id = 10L, petId = 1L, timeOfDay = LocalTime.of(23, 0)),
        )
        quietHoursStore.set(nightWindow)

        scheduler.reschedule(10L)

        assertEquals(emptyList<Any>(), shadowAlarmManager.scheduledAlarms)
    }

    @Test
    fun `turning quiet hours off re-arms the schedule`() = runBlocking {
        scheduleRepository.seed(
            schedule(id = 10L, petId = 1L, timeOfDay = LocalTime.of(23, 0)),
        )
        quietHoursStore.set(nightWindow)
        scheduler.rescheduleAll()
        assertEquals(0, shadowAlarmManager.scheduledAlarms.size)

        quietHoursStore.set(QuietHours.DEFAULT) // user switches quiet hours off
        scheduler.rescheduleAll()

        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
    }
}
