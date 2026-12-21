package com.example.dogfeed.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.dogfeed.R
import com.example.dogfeed.ui.components.DogFeedNavScaffold
import com.example.dogfeed.ui.components.DogFeedTab

/** Placeholder home screen; replaced by the real Home (mockup 01) in Phase 3 / T3.1. */
@Composable
fun HomePlaceholderScreen(
    onTabSelected: (DogFeedTab) -> Unit,
    onNewSchedule: () -> Unit,
    onNewPet: () -> Unit,
    onLogFed: () -> Unit,
) {
    DogFeedNavScaffold(
        currentTab = DogFeedTab.HOME,
        onTabSelected = onTabSelected,
        title = "DogFeed",
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onLogFed,
                icon = { Icon(painterResource(R.drawable.ic_paw), contentDescription = null) },
                text = { Text("Log fed") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Home placeholder", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                "The real home screen (hero card, next feedings, streak) lands in Phase 3.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onNewSchedule) { Text("Open schedule editor (new)") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onNewPet) { Text("Open pet editor (new)") }
        }
    }
}
