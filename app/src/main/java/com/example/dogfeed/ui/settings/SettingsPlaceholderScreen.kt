package com.example.dogfeed.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.dogfeed.ui.components.DogFeedNavScaffold
import com.example.dogfeed.ui.components.DogFeedTab

/**
 * Placeholder settings screen. No mockup exists for it yet (flagged in
 * review); the plan's T0.4 only needs the route to exist.
 */
@Composable
fun SettingsPlaceholderScreen(
    onTabSelected: (DogFeedTab) -> Unit,
) {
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
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Settings placeholder", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                "Theme, reminders, and about rows land once the mockup for this screen exists.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
