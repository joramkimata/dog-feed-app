package tz.co.izwebgroup.dogfeed.data.notifications

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNotificationManager

/**
 * T3.5 "Send test notification" wiring: the button's post goes through the
 * real `feeding_reminders` channel at high importance — the exact path
 * feeding reminders use — and reports honestly when Android blocks it.
 */
@RunWith(RobolectricTestRunner::class)
class FeedingNotifierTestNotificationTest {

    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager
    private lateinit var shadowNotificationManager: ShadowNotificationManager

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        notificationManager = context.getSystemService(NotificationManager::class.java)
        shadowNotificationManager = shadowOf(notificationManager)
    }

    @Test
    fun `posts a test notification on the feeding reminders channel`() {
        shadowNotificationManager.setNotificationsEnabled(true)
        val notifier = FeedingNotifier(context)

        val posted = notifier.postTestNotification()

        assertTrue(posted)
        val notifications = shadowNotificationManager.allNotifications
        assertEquals(1, notifications.size)
        val notification = notifications.single()
        assertEquals(
            "DogFeed test notification",
            notification.extras.getCharSequence(Notification.EXTRA_TITLE),
        )
        assertEquals(FeedingNotifier.CHANNEL_ID, notification.channelId)
        // The real channel exists at high importance, so the test post and a
        // genuine reminder share one delivery path.
        val channel = notificationManager.getNotificationChannel(FeedingNotifier.CHANNEL_ID)
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
    }

    @Test
    fun `reports false and posts nothing when notifications are blocked`() {
        shadowNotificationManager.setNotificationsEnabled(false)
        val notifier = FeedingNotifier(context)

        val posted = notifier.postTestNotification()

        assertFalse(posted)
        assertEquals(0, shadowNotificationManager.allNotifications.size)
    }
}
