package tz.co.izwebgroup.dogfeed.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import tz.co.izwebgroup.dogfeed.BuildConfig
import tz.co.izwebgroup.dogfeed.domain.QuietHours
import tz.co.izwebgroup.dogfeed.permissions.PermissionOutcome
import tz.co.izwebgroup.dogfeed.permissions.PermissionSnapshot
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedNavScaffold
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedTab
import tz.co.izwebgroup.dogfeed.ui.components.SectionCard
import tz.co.izwebgroup.dogfeed.ui.permissions.batteryStatusLabel
import tz.co.izwebgroup.dogfeed.ui.permissions.statusLabel
import java.time.LocalTime

/**
 * Settings (T3.5). No mockup exists — designed from the Phase 0 theme to sit
 * with the other screens: SectionCard groups, titleMedium headers,
 * bodySmall onSurfaceVariant descriptions, FilledTonalButton actions.
 *
 * Sections: reminder permissions (live status + open-settings intents),
 * quiet hours (start/end, honored end-to-end by the reminder layer), a test
 * notification through the real feeding-reminders channel, and about.
 */
@Composable
fun SettingsScreen(
    onTabSelected: (DogFeedTab) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val snapshot by viewModel.permissionSnapshot.collectAsState()
    val quietHours by viewModel.quietHours.collectAsState()
    val testSent by viewModel.testNotificationSent.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    // The real permission toggles live in system Settings; re-read on resume.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.refreshPermissions() }

    DogFeedNavScaffold(
        currentTab = DogFeedTab.SETTINGS,
        onTabSelected = onTabSelected,
        title = "Settings",
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            RemindersSection(
                snapshot = snapshot,
                testSent = testSent,
                onOpenNotificationSettings = {
                    settingsLauncher.launch(viewModel.notificationSettingsIntent())
                },
                onOpenExactAlarmSettings = {
                    settingsLauncher.launch(viewModel.exactAlarmSettingsIntent())
                },
                onOpenBatterySettings = {
                    settingsLauncher.launch(viewModel.batteryOptimizationIntent())
                },
                onSendTestNotification = viewModel::sendTestNotification,
            )
            Spacer(Modifier.height(16.dp))
            QuietHoursSection(
                quietHours = quietHours,
                onToggle = viewModel::setQuietHoursEnabled,
                onStartPicked = viewModel::setQuietHoursStart,
                onEndPicked = viewModel::setQuietHoursEnd,
            )
            Spacer(Modifier.height(16.dp))
            AboutSection()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RemindersSection(
    snapshot: PermissionSnapshot,
    testSent: Boolean?,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onSendTestNotification: () -> Unit,
) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Text("Reminders", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Everything the reminder engine depends on. Rows marked \"Needed\" " +
                "open the system setting that fixes them.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        PermissionRow(
            label = "Notifications",
            status = snapshot.notifications.statusLabel(),
            statusColor = outcomeColor(snapshot.notifications),
            showFix = snapshot.notifications == PermissionOutcome.DENIED,
            onFix = onOpenNotificationSettings,
        )
        PermissionRow(
            label = "Exact alarms",
            status = snapshot.exactAlarms.statusLabel(),
            statusColor = outcomeColor(snapshot.exactAlarms),
            showFix = snapshot.exactAlarms == PermissionOutcome.DENIED,
            onFix = onOpenExactAlarmSettings,
        )
        PermissionRow(
            label = "Battery optimization",
            status = batteryStatusLabel(snapshot.batteryUnrestricted),
            // Recommended, never blocking — so "Recommended" is not an error tone.
            statusColor = if (snapshot.batteryUnrestricted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            showFix = !snapshot.batteryUnrestricted,
            onFix = onOpenBatterySettings,
        )
        Spacer(Modifier.height(12.dp))
        FilledTonalButton(
            onClick = onSendTestNotification,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Send test notification")
        }
        when (testSent) {
            true -> {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Posted on the \"Feeding reminders\" channel — check your shade.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            false -> {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Android blocked it — allow notifications first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            null -> Unit
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    status: String,
    statusColor: Color,
    showFix: Boolean,
    onFix: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Weighted so the label wraps instead of colliding with the status
        // + "Open settings" button at large font scales.
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(end = 8.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                status,
                style = MaterialTheme.typography.labelLarge,
                color = statusColor,
            )
            if (showFix) {
                TextButton(onClick = onFix) { Text("Open settings") }
            }
        }
    }
}

@Composable
private fun outcomeColor(outcome: PermissionOutcome): Color = when (outcome) {
    PermissionOutcome.GRANTED -> MaterialTheme.colorScheme.primary
    PermissionOutcome.DENIED -> MaterialTheme.colorScheme.error
    PermissionOutcome.NOT_REQUIRED -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun QuietHoursSection(
    quietHours: QuietHours,
    onToggle: (Boolean) -> Unit,
    onStartPicked: (LocalTime) -> Unit,
    onEndPicked: (LocalTime) -> Unit,
) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Quiet hours", style = MaterialTheme.typography.titleMedium)
                Text(
                    "No reminders — and no missed-feed marks — for feedings " +
                        "inside this window.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = quietHours.enabled, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(4.dp))
        TimeRow(
            label = "Starts",
            time = quietHours.start,
            enabled = quietHours.enabled,
            onPicked = onStartPicked,
        )
        TimeRow(
            label = "Ends",
            time = quietHours.end,
            enabled = quietHours.enabled,
            onPicked = onEndPicked,
        )
    }
}

@Composable
private fun TimeRow(
    label: String,
    time: LocalTime,
    enabled: Boolean,
    onPicked: (LocalTime) -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 12dp vertical padding keeps the row at the 48dp minimum
            // touch target at normal font scale.
            .clickable(enabled = enabled) { showPicker = true }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
            formatTime(time),
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
    if (showPicker) {
        val state = rememberTimePickerState(
            initialHour = time.hour,
            initialMinute = time.minute,
            is24Hour = false,
        )
        TimePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onPicked(LocalTime.of(state.hour, state.minute))
                    showPicker = false
                }) {
                    Text("OK")
                }
            },
            title = { Text(label) },
        ) {
            TimePicker(state = state)
        }
    }
}

@Composable
private fun AboutSection() {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Text("About", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text("DogFeed", style = MaterialTheme.typography.bodyMedium)
        Text(
            "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Feeding reminders for your dogs — right on time, never inside quiet hours.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Locale-independent 12-hour clock face, e.g. 22:05 → "10:05 PM". */
private fun formatTime(time: LocalTime): String {
    val hour12 = when (val h = time.hour % 12) {
        0 -> 12
        else -> h
    }
    val amPm = if (time.hour < 12) "AM" else "PM"
    return "$hour12:${time.minute.toString().padStart(2, '0')} $amPm"
}
