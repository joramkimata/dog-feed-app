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
import com.example.dogfeed.ui.editor.PetEditorPlaceholderScreen
import com.example.dogfeed.ui.editor.ScheduleEditorPlaceholderScreen
import com.example.dogfeed.ui.editor.LogSheetPlaceholderScreen
import com.example.dogfeed.ui.history.HistoryPlaceholderScreen
import com.example.dogfeed.ui.home.HomePlaceholderScreen
import com.example.dogfeed.ui.pets.PetsPlaceholderScreen
import com.example.dogfeed.ui.settings.SettingsPlaceholderScreen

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
            HomePlaceholderScreen(
                onTabSelected = { navController.navigateToTab(it) },
                onNewSchedule = { navController.navigate(DogFeedRoutes.scheduleEditor()) },
                onNewPet = { navController.navigate(DogFeedRoutes.petEditor()) },
                onLogFed = { navController.navigate(DogFeedRoutes.LOG_SHEET) },
            )
        }
        composable(DogFeedRoutes.PETS) {
            PetsPlaceholderScreen(
                onTabSelected = { navController.navigateToTab(it) },
                onNewPet = { navController.navigate(DogFeedRoutes.petEditor()) },
            )
        }
        composable(DogFeedRoutes.HISTORY) {
            HistoryPlaceholderScreen(
                onTabSelected = { navController.navigateToTab(it) },
                onOpenLogSheet = { navController.navigate(DogFeedRoutes.LOG_SHEET) },
            )
        }
        composable(DogFeedRoutes.SETTINGS) {
            SettingsPlaceholderScreen(
                onTabSelected = { navController.navigateToTab(it) },
            )
        }
        composable(DogFeedRoutes.SCHEDULE_NEW) {
            ScheduleEditorPlaceholderScreen(
                scheduleId = null,
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = DogFeedRoutes.SCHEDULE_EDIT,
            arguments = listOf(navArgument("scheduleId") { type = NavType.LongType }),
        ) { entry ->
            ScheduleEditorPlaceholderScreen(
                scheduleId = entry.arguments?.getLong("scheduleId"),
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
