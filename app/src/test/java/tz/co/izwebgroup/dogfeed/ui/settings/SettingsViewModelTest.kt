package tz.co.izwebgroup.dogfeed.ui.settings

import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import tz.co.izwebgroup.dogfeed.data.notifications.FeedingNotifier
import tz.co.izwebgroup.dogfeed.domain.FakeQuietHoursStore
import tz.co.izwebgroup.dogfeed.domain.FakeReminderScheduler
import tz.co.izwebgroup.dogfeed.domain.QuietHours
import tz.co.izwebgroup.dogfeed.permissions.AndroidReminderPermissionChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.LocalTime

/**
 * The Settings ViewModel's quiet-hours contract (T3.5): every edit is
 * persisted to the store and followed by a full re-arm, so the reminder
 * layer picks the new window up immediately. The test-notification button
 * reports what the notifier actually achieved.
 *
 * Robolectric runs the test on the main looper thread, so the ViewModel's
 * `viewModelScope.launch` bodies complete synchronously; the looper idle
 * below is a no-op safety net in case a body is ever posted instead.
 */
@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {

    private lateinit var context: Context
    private lateinit var quietHoursStore: FakeQuietHoursStore
    private lateinit var reminderScheduler: FakeReminderScheduler
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        quietHoursStore = FakeQuietHoursStore()
        reminderScheduler = FakeReminderScheduler()
        viewModel = SettingsViewModel(
            permissionChecker = AndroidReminderPermissionChecker(context),
            quietHoursStore = quietHoursStore,
            reminderScheduler = reminderScheduler,
            feedingNotifier = FeedingNotifier(context),
        )
    }

    private fun idleMain() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `toggling quiet hours persists the change and re-arms alarms`() {
        viewModel.setQuietHoursEnabled(true)
        idleMain()

        assertEquals(listOf(QuietHours.DEFAULT.copy(enabled = true)), quietHoursStore.writes)
        assertEquals(1, reminderScheduler.rescheduleAllCalls.size)
    }

    @Test
    fun `picking times persists them against the current window`() {
        viewModel.setQuietHoursEnabled(true)
        viewModel.setQuietHoursStart(LocalTime.of(21, 30))
        viewModel.setQuietHoursEnd(LocalTime.of(7, 0))
        idleMain()

        assertEquals(
            listOf(
                QuietHours.DEFAULT.copy(enabled = true),
                QuietHours.DEFAULT.copy(enabled = true, start = LocalTime.of(21, 30)),
                QuietHours.DEFAULT.copy(
                    enabled = true,
                    start = LocalTime.of(21, 30),
                    end = LocalTime.of(7, 0),
                ),
            ),
            quietHoursStore.writes,
        )
        assertEquals(3, reminderScheduler.rescheduleAllCalls.size)
    }

    @Test
    fun `test notification reports whether android allowed it`() {
        val notificationManager = context.getSystemService(NotificationManager::class.java)

        shadowOf(notificationManager).setNotificationsEnabled(false)
        viewModel.sendTestNotification()
        assertEquals(false, viewModel.testNotificationSent.value)

        shadowOf(notificationManager).setNotificationsEnabled(true)
        viewModel.sendTestNotification()
        assertTrue(viewModel.testNotificationSent.value == true)
        assertEquals(1, shadowOf(notificationManager).allNotifications.size)
    }
}
