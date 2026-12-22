package tz.co.izwebgroup.dogfeed.permissions

/** Outcome of checking one reminder-related permission. */
enum class PermissionOutcome {
    /** The user (or the platform, pre-permission eras) has granted it. */
    GRANTED,

    /** Declared but not granted; the UI must offer a request or Settings path. */
    DENIED,

    /** The OS version needs no permission for this; nothing to ask for. */
    NOT_REQUIRED,
}

/**
 * Point-in-time status of everything the reminder engine depends on.
 * Pure data so the gating rule is unit-testable on the JVM.
 */
data class PermissionSnapshot(
    val notifications: PermissionOutcome,
    val exactAlarms: PermissionOutcome,
    /** True when the app is on the battery-optimization allowlist. */
    val batteryUnrestricted: Boolean,
)

enum class ReminderGate {
    /** Reminders can fire reliably. */
    READY,

    /** At least one *required* permission is missing. */
    NEEDS_SETUP,
}

/**
 * Battery optimization is deliberately NOT required: Doze still delivers
 * `setExactAndAllowWhileIdle` alarms, just possibly late, so the app offers
 * the allowlist as a strongly recommended extra instead of blocking on it.
 */
fun PermissionSnapshot.gate(): ReminderGate = when {
    notifications == PermissionOutcome.DENIED -> ReminderGate.NEEDS_SETUP
    exactAlarms == PermissionOutcome.DENIED -> ReminderGate.NEEDS_SETUP
    else -> ReminderGate.READY
}
