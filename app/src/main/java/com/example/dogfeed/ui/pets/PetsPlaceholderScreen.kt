package com.example.dogfeed.ui.pets

import androidx.compose.runtime.Composable
import com.example.dogfeed.ui.components.DogFeedTab

/**
 * Navigation entry point kept under its original name so the shared
 * [com.example.dogfeed.ui.navigation.DogFeedNavHost] keeps routing to the
 * real screen without any shared-file edit. T3.4 replaced the placeholder
 * body with [PetsScreen]; the integrator may rewire the route to call
 * [PetsScreen] directly and delete this shim.
 *
 * [onNewPet] (the old route to the pet editor screen) is unused: T3.4's
 * add/edit flow is an in-screen sheet, so the Pets tab never navigates away.
 */
@Composable
fun PetsPlaceholderScreen(
    onTabSelected: (DogFeedTab) -> Unit,
    onNewPet: () -> Unit,
) {
    PetsScreen(onTabSelected = onTabSelected)
}
