package com.example.dogfeed.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.dogfeed.ui.components.DogFeedNavScaffold
import com.example.dogfeed.ui.components.DogFeedTab

/** Placeholder history screen; replaced by the real History (mockup 03) in Phase 3 / T3.3. */
@Composable
fun HistoryPlaceholderScreen(
    onTabSelected: (DogFeedTab) -> Unit,
    onOpenLogSheet: () -> Unit,
) {
    DogFeedNavScaffold(
        currentTab = DogFeedTab.HISTORY,
        onTabSelected = onTabSelected,
        title = "History",
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("History placeholder", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                "Feeding log with filters lands in Phase 3.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            OutlinedButton(onClick = onOpenLogSheet) { Text("Open log sheet") }
        }
    }
}
