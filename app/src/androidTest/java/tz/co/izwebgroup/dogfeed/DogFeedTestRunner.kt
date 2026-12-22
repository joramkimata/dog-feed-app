package tz.co.izwebgroup.dogfeed

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import dagger.hilt.android.testing.HiltTestApplication

/**
 * Instrumentation runner for the app's test suite (TASK-19). Hilt 2.61 ships
 * no runner of its own, so this is the documented pattern: swap the real
 * [tz.co.izwebgroup.dogfeed.DogFeedApplication] for Hilt's
 * [HiltTestApplication], which installs the test Hilt graph but deliberately
 * does NOT run the app's `onCreate` — no debug seeding, no reconcile worker
 * enqueue, no alarm re-arm — keeping instrumentation runs deterministic.
 */
class DogFeedTestRunner : AndroidJUnitRunner() {
    override fun newApplication(
        cl: ClassLoader,
        className: String,
        context: Context,
    ): Application = super.newApplication(
        cl,
        HiltTestApplication::class.java.name,
        context,
    )

    /**
     * The app gates its whole UI behind the reminder permissions (see
     * [tz.co.izwebgroup.dogfeed.permissions.PermissionSnapshot.gate]), so the
     * UI tests need them granted before the first activity composition.
     * UiAutomation shell commands run as the shell user — the same privilege
     * `adb shell pm grant` / `appops set` have — which makes the suite
     * self-healing on a freshly wiped device instead of requiring manual
     * setup steps. Battery optimization is deliberately NOT granted: the gate
     * does not require it.
     */
    override fun onStart() {
        grantReminderPermissions()
        super.onStart()
    }

    private fun grantReminderPermissions() {
        val packageName = targetContext.packageName
        val commands = listOf(
            "pm grant $packageName android.permission.POST_NOTIFICATIONS",
            "appops set $packageName SCHEDULE_EXACT_ALARM allow",
        )
        val uiAutomation = uiAutomation
        commands.forEach { command ->
            runCatching {
                uiAutomation.executeShellCommand(command).close()
            }
        }
    }
}
