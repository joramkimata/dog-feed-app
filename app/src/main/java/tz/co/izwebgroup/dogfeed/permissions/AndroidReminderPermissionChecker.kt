package tz.co.izwebgroup.dogfeed.permissions

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads live permission status from the system and builds the intents the
 * onboarding / Settings rows use to fix each one. The gating rule itself is
 * pure and lives in [PermissionSnapshot]; this class only observes Android.
 */
@Singleton
class AndroidReminderPermissionChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun snapshot(): PermissionSnapshot = PermissionSnapshot(
        notifications = notificationsOutcome(),
        exactAlarms = exactAlarmsOutcome(),
        batteryUnrestricted = batteryOutcome(),
    )

    private fun notificationsOutcome(): PermissionOutcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return PermissionOutcome.NOT_REQUIRED
        val granted = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        return if (granted) PermissionOutcome.GRANTED else PermissionOutcome.DENIED
    }

    private fun exactAlarmsOutcome(): PermissionOutcome {
        // Exact alarms need no permission below API 31.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return PermissionOutcome.NOT_REQUIRED
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        return if (alarmManager.canScheduleExactAlarms()) {
            PermissionOutcome.GRANTED
        } else {
            PermissionOutcome.DENIED
        }
    }

    private fun batteryOutcome(): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java)
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** Per-app "Alarms & reminders" toggle (API 31+); app details below that. */
    fun exactAlarmSettingsIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                .setData(Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return appDetailsIntent()
    }

    /**
     * System dialog offering the battery-optimization allowlist. Honest copy
     * lives in the UI; this is just the intent.
     */
    fun batteryOptimizationIntent(): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData(Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** App details screen — the universal fallback when a direct toggle is unavailable. */
    fun appDetailsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * The app's system notification-settings page (API 26+), where the
     * "Allow notifications" master toggle lives. Settings' Settings rows use
     * this once the onboarding runtime request has been spent.
     */
    fun notificationSettingsIntent(): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
