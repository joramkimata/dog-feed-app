package com.example.dogfeed.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.dogfeed.permissions.PermissionOutcome
import com.example.dogfeed.ui.components.DogFeedNavScaffold
import com.example.dogfeed.ui.components.DogFeedTab
import com.example.dogfeed.ui.components.SectionCard
import com.example.dogfeed.ui.permissions.ReminderPermissionsViewModel
import com.example.dogfeed.ui.permissions.batteryStatusLabel
import com.example.dogfeed.ui.permissions.statusLabel

/**
 * Placeholder settings screen. No mockup exists for it yet (flagged in
 * review); the plan's T0.4 only needs the route to exist. T2.1 adds a
 * minimal reminder-permission status mirror; T3.5 owns the real design.
 */
@Composable
fun SettingsPlaceholderScreen(
    onTabSelected: (DogFeedTab) -> Unit,
    viewModel: ReminderPermissionsViewModel = hiltViewModel(),
) {
    val snapshot by viewModel.snapshot.collectAsState()
    DogFeedNavScaffold(
        currentTab = DogFeedTab.SETTINGS,
        onTabSelected = onTabSelected,
        title = "Settings",
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(24.dp),
        ) {
            SectionCard(modifier = Modifier.fillMaxWidth()) {
                Text("Reminders", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Status only — fix anything marked \"Needed\" from the app's " +
                        "system settings or by reinstalling the prompt via onboarding.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                PermissionStatusRow(
                    "Notifications",
                    snapshot.notifications.statusLabel(),
                    ok = snapshot.notifications == PermissionOutcome.GRANTED,
                )
                PermissionStatusRow(
                    "Exact alarms",
                    snapshot.exactAlarms.statusLabel(),
                    ok = snapshot.exactAlarms == PermissionOutcome.GRANTED,
                )
                PermissionStatusRow(
                    "Battery optimization",
                    batteryStatusLabel(snapshot.batteryUnrestricted),
                    ok = snapshot.batteryUnrestricted,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Theme and about rows land once the mockup for this screen exists.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PermissionStatusRow(label: String, status: String, ok: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            status,
            style = MaterialTheme.typography.labelLarge,
            color = if (ok) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
