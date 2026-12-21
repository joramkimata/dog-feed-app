package com.example.dogfeed.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.dogfeed.permissions.ReminderGate
import com.example.dogfeed.permissions.gate
import com.example.dogfeed.ui.onboarding.OnboardingScreen
import com.example.dogfeed.ui.permissions.ReminderPermissionsViewModel
import com.example.dogfeed.ui.components.DogFeedTab
import com.example.dogfeed.ui.editor.PetEditorPlaceholderScreen
import com.example.dogfeed.ui.editor.LogSheetPlaceholderScreen
import com.example.dogfeed.ui.editor.ScheduleEditorScreen
import com.example.dogfeed.ui.history.HistoryScreen
import com.example.dogfeed.ui.home.HomeScreen
import com.example.dogfeed.ui.pets.PetsScreen
import com.example.dogfeed.ui.settings.SettingsScreen

/** App entry point inside [com.example.dogfeed.ui.theme.DogFeedTheme]. */
@Composable
fun DogFeedApp() {
    // T2.1 gate: the reminder engine cannot fire without the required
    // permissions, so onboarding blocks the app until they are granted.
    val permissionsViewModel: ReminderPermissionsViewModel = hiltViewModel()
    val snapshot by permissionsViewModel.snapshot.collectAsState()
    LaunchedEffect(Unit) { permissionsViewModel.refresh() }

    if (snapshot.gate() == ReminderGate.NEEDS_SETUP) {
        OnboardingScreen(onContinue = { permissionsViewModel.refresh() })
        return
    }
    DogFeedNavGraph(navController = rememberNavController())
}

@Composable
private fun DogFeedNavGraph(navController: NavHostController) {
    NavHost(navController = navController, startDestination = DogFeedRoutes.HOME) {
        composable(DogFeedRoutes.HOME) {
            HomeScreen(
                onTabSelected = { navController.navigateToTab(it) },
                // T3.4 moved pet add/edit into an in-screen sheet on the
                // Pets tab, so "add a pet" lands there instead of the old
                // pet-editor placeholder route.
                onNewPet = { navController.navigateToTab(DogFeedTab.PETS) },
                onNewSchedule = { navController.navigate(DogFeedRoutes.scheduleEditor()) },
                onEditSchedule = { id -> navController.navigate(DogFeedRoutes.scheduleEditor(id)) },
            )
        }
        composable(DogFeedRoutes.PETS) {
            PetsScreen(
                onTabSelected = { navController.navigateToTab(it) },
            )
        }
        composable(DogFeedRoutes.HISTORY) {
            HistoryScreen(
                onTabSelected = { navController.navigateToTab(it) },
            )
        }
        composable(DogFeedRoutes.SETTINGS) {
            SettingsScreen(
                onTabSelected = { navController.navigateToTab(it) },
            )
        }
        composable(DogFeedRoutes.SCHEDULE_NEW) {
            ScheduleEditorScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = DogFeedRoutes.SCHEDULE_EDIT,
            arguments = listOf(navArgument("scheduleId") { type = NavType.LongType }),
        ) {
            // The scheduleId argument reaches ScheduleEditorViewModel via
            // its SavedStateHandle, so the screen needs no extra parameter.
            ScheduleEditorScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(DogFeedRoutes.PET_NEW) {
            PetEditorPlaceholderScreen(
                petId = null,
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = DogFeedRoutes.PET_EDIT,
            arguments = listOf(navArgument("petId") { type = NavType.LongType }),
        ) { entry ->
            PetEditorPlaceholderScreen(
                petId = entry.arguments?.getLong("petId"),
                onBack = { navController.popBackStack() },
            )
        }
        composable(DogFeedRoutes.LOG_SHEET) {
            LogSheetPlaceholderScreen(onBack = { navController.popBackStack() })
        }
    }
}
