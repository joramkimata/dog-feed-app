package tz.co.izwebgroup.dogfeed.permissions

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The T2.1 gating rule is pure, so it is tested on the JVM without any
 * Android machinery: reminders are blocked only by the two *required*
 * permissions; battery optimization is a recommendation.
 */
class PermissionGateTest {

    private fun snapshot(
        notifications: PermissionOutcome = PermissionOutcome.GRANTED,
        exactAlarms: PermissionOutcome = PermissionOutcome.GRANTED,
        batteryUnrestricted: Boolean = true,
    ) = PermissionSnapshot(notifications, exactAlarms, batteryUnrestricted)

    @Test
    fun `everything granted is ready`() {
        assertEquals(ReminderGate.READY, snapshot().gate())
    }

    @Test
    fun `legacy OS versions with no permissions needed are ready`() {
        assertEquals(
            ReminderGate.READY,
            snapshot(
                notifications = PermissionOutcome.NOT_REQUIRED,
                exactAlarms = PermissionOutcome.NOT_REQUIRED,
            ).gate(),
        )
    }

    @Test
    fun `denied notifications block the gate`() {
        assertEquals(
            ReminderGate.NEEDS_SETUP,
            snapshot(notifications = PermissionOutcome.DENIED).gate(),
        )
    }

    @Test
    fun `denied exact alarms block the gate`() {
        assertEquals(
            ReminderGate.NEEDS_SETUP,
            snapshot(exactAlarms = PermissionOutcome.DENIED).gate(),
        )
    }

    @Test
    fun `both required permissions denied still blocks`() {
        assertEquals(
            ReminderGate.NEEDS_SETUP,
            snapshot(
                notifications = PermissionOutcome.DENIED,
                exactAlarms = PermissionOutcome.DENIED,
            ).gate(),
        )
    }

    @Test
    fun `battery optimization alone never blocks`() {
        assertEquals(
            ReminderGate.READY,
            snapshot(batteryUnrestricted = false).gate(),
        )
    }

    @Test
    fun `battery optimization with a required denial still blocks`() {
        assertEquals(
            ReminderGate.NEEDS_SETUP,
            snapshot(
                notifications = PermissionOutcome.DENIED,
                batteryUnrestricted = false,
            ).gate(),
        )
    }
}
