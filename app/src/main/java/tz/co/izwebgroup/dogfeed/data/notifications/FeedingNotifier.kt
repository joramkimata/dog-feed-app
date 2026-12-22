package tz.co.izwebgroup.dogfeed.data.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import tz.co.izwebgroup.dogfeed.MainActivity
import tz.co.izwebgroup.dogfeed.R
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.reminder.FeedingActionReceiver
import tz.co.izwebgroup.dogfeed.data.reminder.AndroidReminderScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds and posts the feeding reminder (T2.3) on the high-importance
 * `feeding_reminders` channel. Notification id = schedule id, so two
 * schedules never overwrite each other's reminder.
 */
@Singleton
class FeedingNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val notificationManager = NotificationManagerCompat.from(context)

    /** Idempotent; called at app start and again before posting. */
    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Feeding reminders",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Mealtimes for your dogs, with Feed now and Snooze actions"
        }
        context.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    fun postReminder(schedule: FeedingSchedule, pet: Pet) {
        ensureChannel()
        // Defensive: posting without POST_NOTIFICATIONS throws for apps
        // targeted at 33+; the T2.1 gate keeps normal flow inside permission.
        if (!notificationManager.areNotificationsEnabled()) return

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_paw)
            .setContentTitle(
                ReminderTexts.reminderTitle(pet.name, schedule.timeOfDay, schedule.portionGrams),
            )
            .setContentText(ReminderTexts.reminderBody(schedule.timeOfDay))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(appPendingIntent())
            .addAction(
                R.drawable.ic_paw,
                "Feed now",
                actionPendingIntent(FeedingActionReceiver.ACTION_FEED_NOW, schedule.id),
            )
            .addAction(
                R.drawable.ic_paw,
                "Snooze 15m",
                actionPendingIntent(FeedingActionReceiver.ACTION_SNOOZE, schedule.id),
            )

        // Pet photo when the profile has one; until the profile-picture work
        // lands (photoUri is always null), fall back to the app icon so the
        // reminder still renders with a large image slot. Runs on the
        // receiver's background thread, so decoding here is fine.
        val photoBitmap = pet.photoUri?.takeIf { it.isNotBlank() }?.let { uri ->
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uri))
                    ?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
        builder.setStyle(
            NotificationCompat.BigPictureStyle()
                .bigPicture(photoBitmap ?: appIconBitmap()),
        )

        notificationManager.notify(schedule.id.toInt(), builder.build())
    }

    fun cancel(scheduleId: Long) {
        notificationManager.cancel(scheduleId.toInt())
    }

    /**
     * Posts a clearly-labelled test reminder on the same channel real
     * feeding reminders use (T3.5 "Send test notification"), so the button
     * exercises the exact delivery path. No Feed now / Snooze actions — a
     * test must not write logs. Returns false when Android would block the
     * post (notifications disabled), so the UI can say so instead of
     * failing silently.
     */
    fun postTestNotification(): Boolean {
        ensureChannel()
        if (!notificationManager.areNotificationsEnabled()) return false
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_paw)
            .setContentTitle("DogFeed test notification")
            .setContentText("If you can see this, feeding reminders are set up correctly.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(appPendingIntent())
        notificationManager.notify(TEST_NOTIFICATION_ID, builder.build())
        return true
    }

    private fun appPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun actionPendingIntent(action: String, scheduleId: Long): PendingIntent {
        val intent = Intent(context, FeedingActionReceiver::class.java).apply {
            this.action = action
            putExtra(AndroidReminderScheduler.EXTRA_SCHEDULE_ID, scheduleId)
        }
        return PendingIntent.getBroadcast(
            context,
            // Per-action request codes; the schedule id alone identifies it.
            (if (action == FeedingActionReceiver.ACTION_FEED_NOW) REQUEST_CODE_FEED_NOW
            else REQUEST_CODE_SNOOZE) + scheduleId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Renders the adaptive launcher icon to a bitmap for the big-picture slot. */
    private fun appIconBitmap(): Bitmap? = runCatching {
        val drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
            ?: return null
        val width = drawable.intrinsicWidth
        val height = drawable.intrinsicHeight
        if (width <= 0 || height <= 0) return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, width, height)
        drawable.draw(canvas)
        bitmap
    }.getOrNull()

    companion object {
        const val CHANNEL_ID = "feeding_reminders"
        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_FEED_NOW = 200_000
        private const val REQUEST_CODE_SNOOZE = 300_000

        /** Fixed id for the Settings test notification, far from autoincrement schedule ids. */
        const val TEST_NOTIFICATION_ID = 1_000_000
    }
}
