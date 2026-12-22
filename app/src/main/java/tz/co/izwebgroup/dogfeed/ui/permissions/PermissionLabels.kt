package tz.co.izwebgroup.dogfeed.ui.permissions

import tz.co.izwebgroup.dogfeed.permissions.PermissionOutcome

/** Short status words shared by the onboarding cards and the Settings rows. */
fun PermissionOutcome.statusLabel(): String = when (this) {
    PermissionOutcome.GRANTED -> "Allowed"
    PermissionOutcome.DENIED -> "Needed"
    PermissionOutcome.NOT_REQUIRED -> "Not needed"
}

fun batteryStatusLabel(unrestricted: Boolean): String =
    if (unrestricted) "Allowed" else "Recommended"
