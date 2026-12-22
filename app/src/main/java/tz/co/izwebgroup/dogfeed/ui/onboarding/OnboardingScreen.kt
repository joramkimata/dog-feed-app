package tz.co.izwebgroup.dogfeed.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import tz.co.izwebgroup.dogfeed.permissions.PermissionOutcome
import tz.co.izwebgroup.dogfeed.permissions.ReminderGate
import tz.co.izwebgroup.dogfeed.ui.components.PawIcon
import tz.co.izwebgroup.dogfeed.ui.components.SectionCard
import tz.co.izwebgroup.dogfeed.ui.permissions.ReminderGateState
import tz.co.izwebgroup.dogfeed.ui.permissions.ReminderPermissionsViewModel
import tz.co.izwebgroup.dogfeed.ui.permissions.batteryStatusLabel
import tz.co.izwebgroup.dogfeed.ui.permissions.statusLabel

/**
 * Full-screen gate shown until the required reminder permissions are granted
 * (T2.1). No bottom nav — this is not a tab, it blocks the app until the
 * reminder engine can actually fire.
 *
 * Copy is deliberately honest about what each permission does and what
 * happens if the user says no: exact alarms and battery are the two places
 * Android silently bends "remind me at 07:30" into "sometime around 07:30".
 */
@Composable
fun OnboardingScreen(
    onContinue: () -> Unit,
    viewModel: ReminderPermissionsViewModel = hiltViewModel(),
) {
    val snapshot by viewModel.snapshot.collectAsState()
    val state = ReminderGateState.of(snapshot)
    val lifecycleOwner = LocalLifecycleOwner.current

    // The real toggles live in system Settings; re-read status on every resume.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refresh() }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.refresh() }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(32.dp))
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PawIcon(
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Set up feeding reminders",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "DogFeed works by notifying you at each scheduled feeding time. " +
                    "Android decides how reliably that can happen — here is exactly " +
                    "what it needs.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))

            PermissionCard(
                title = "Notifications",
                requirement = "Required",
                body = "Sends the feeding reminders themselves. Without this, " +
                    "DogFeed cannot remind you at all.",
                outcome = state.snapshot.notifications,
                action = {
                    CardAction("Allow") {
                        notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
            Spacer(Modifier.height(12.dp))

            PermissionCard(
                title = "Exact alarms",
                requirement = "Required",
                body = "Android may delay alarms to save battery, turning " +
                    "\"remind at 07:30\" into \"sometime after 07:30\". Exact alarms " +
                    "keep feeding times punctual. If you deny this, you can allow it " +
                    "later in DogFeed's system settings.",
                outcome = state.snapshot.exactAlarms,
                action = {
                    CardAction("Allow") {
                        settingsLauncher.launch(viewModel.exactAlarmSettingsIntent())
                    }
                },
            )
            Spacer(Modifier.height(12.dp))

            PermissionCard(
                title = "Run without battery optimization",
                requirement = "Recommended",
                body = "DogFeed works without this, but battery saver can hold " +
                    "reminders back while the phone sleeps. Being allowlisted means " +
                    "reminders fire on time even in deep idle. You can skip this and " +
                    "change it later in Settings.",
                outcome = if (state.snapshot.batteryUnrestricted) {
                    PermissionOutcome.GRANTED
                } else {
                    PermissionOutcome.DENIED
                },
                action = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardAction("Allow") {
                            settingsLauncher.launch(viewModel.batteryOptimizationIntent())
                        }
                        TextButton(onClick = { /* Recommended only: no action needed. */ }) {
                            Text("Skip")
                        }
                    }
                },
            )

            Spacer(Modifier.height(32.dp))
            Button(
                onClick = onContinue,
                enabled = state.gate == ReminderGate.READY,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.gate == ReminderGate.READY) "Continue" else "Allow the required permissions to continue")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    requirement: String,
    body: String,
    outcome: PermissionOutcome,
    action: @Composable () -> Unit,
) {
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    requirement,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (requirement == "Required") {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Text(
                outcome.statusLabel(),
                style = MaterialTheme.typography.labelLarge,
                color = if (outcome == PermissionOutcome.GRANTED) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (outcome != PermissionOutcome.GRANTED) {
            Spacer(Modifier.height(12.dp))
            Row { action() }
        }
    }
}

@Composable
private fun CardAction(label: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick) { Text(label) }
}
