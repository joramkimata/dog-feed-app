package com.example.dogfeed.ui.settings

import androidx.compose.runtime.Composable
import com.example.dogfeed.ui.components.DogFeedTab

/**
 * The T2.1 placeholder, now a thin alias for the real T3.5 [SettingsScreen].
 *
 * Kept — rather than rewiring DogFeedNavHost — so the five parallel Phase 3
 * branches never conflict on the shared nav graph. The integration pass can
 * point the SETTINGS route at [SettingsScreen] directly and delete this file.
 */
@Composable
fun SettingsPlaceholderScreen(
    onTabSelected: (DogFeedTab) -> Unit,
) {
    SettingsScreen(onTabSelected = onTabSelected)
}
