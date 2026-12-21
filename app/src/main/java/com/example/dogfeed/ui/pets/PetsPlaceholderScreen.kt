package com.example.dogfeed.ui.pets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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

/** Placeholder pets screen; replaced by the real Pets (mockup 04) in Phase 3 / T3.4. */
@Composable
fun PetsPlaceholderScreen(
    onTabSelected: (DogFeedTab) -> Unit,
    onNewPet: () -> Unit,
) {
    DogFeedNavScaffold(
        currentTab = DogFeedTab.PETS,
        onTabSelected = onTabSelected,
        title = "Pets",
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewPet,
                icon = { Icon(painterResource(R.drawable.ic_paw), contentDescription = null) },
                text = { Text("Add pet") },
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
            Text("Pets placeholder", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                "Pet cards (name, breed, age, feeding count) land in Phase 3.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            OutlinedButton(onClick = onNewPet) { Text("Open pet editor (new)") }
        }
    }
}
