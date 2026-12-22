package tz.co.izwebgroup.dogfeed.ui.navigation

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
import tz.co.izwebgroup.dogfeed.permissions.ReminderGate
import tz.co.izwebgroup.dogfeed.permissions.gate
import tz.co.izwebgroup.dogfeed.ui.onboarding.OnboardingScreen
import tz.co.izwebgroup.dogfeed.ui.permissions.ReminderPermissionsViewModel
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedTab
import tz.co.izwebgroup.dogfeed.ui.editor.ScheduleEditorScreen
import tz.co.izwebgroup.dogfeed.ui.history.HistoryScreen
import tz.co.izwebgroup.dogfeed.ui.home.HomeScreen
import tz.co.izwebgroup.dogfeed.ui.motion.DogFeedNavTransitions
import tz.co.izwebgroup.dogfeed.ui.pets.PetsScreen
import tz.co.izwebgroup.dogfeed.ui.settings.SettingsScreen

/** App entry point inside [tz.co.izwebgroup.dogfeed.ui.theme.DogFeedTheme]. */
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
    // Motion layer (TASK-20): tab switches fade + rise, the schedule editor
    // pushes on a spring. All null (instant swaps) under reduced motion.
    val tabEnter = DogFeedNavTransitions.tabEnter()
    val tabExit = DogFeedNavTransitions.tabExit()
    val tabPopEnter = DogFeedNavTransitions.tabPopEnter()
    val tabPopExit = DogFeedNavTransitions.tabPopExit()
    val detailEnter = DogFeedNavTransitions.detailEnter()
    val detailExit = DogFeedNavTransitions.detailExit()
    val detailPopExit = DogFeedNavTransitions.detailPopExit()

    NavHost(navController = navController, startDestination = DogFeedRoutes.HOME) {
        composable(
            route = DogFeedRoutes.HOME,
            enterTransition = { tabEnter },
            exitTransition = { tabExit },
            popEnterTransition = { tabPopEnter },
            popExitTransition = { tabPopExit },
        ) {
            HomeScreen(
                onTabSelected = { navController.navigateToTab(it) },
                // T3.4 moved pet add/edit into an in-screen sheet on the Pets
                // tab, so "add a pet" lands there.
                onNewPet = { navController.navigateToTab(DogFeedTab.PETS) },
                onNewSchedule = { navController.navigate(DogFeedRoutes.scheduleEditor()) },
                onEditSchedule = { id -> navController.navigate(DogFeedRoutes.scheduleEditor(id)) },
            )
        }
        composable(
            route = DogFeedRoutes.PETS,
            enterTransition = { tabEnter },
            exitTransition = { tabExit },
            popEnterTransition = { tabPopEnter },
            popExitTransition = { tabPopExit },
        ) {
            PetsScreen(
                onTabSelected = { navController.navigateToTab(it) },
            )
        }
        composable(
            route = DogFeedRoutes.HISTORY,
            enterTransition = { tabEnter },
            exitTransition = { tabExit },
            popEnterTransition = { tabPopEnter },
            popExitTransition = { tabPopExit },
        ) {
            HistoryScreen(
                onTabSelected = { navController.navigateToTab(it) },
            )
        }
        composable(
            route = DogFeedRoutes.SETTINGS,
            enterTransition = { tabEnter },
            exitTransition = { tabExit },
            popEnterTransition = { tabPopEnter },
            popExitTransition = { tabPopExit },
        ) {
            SettingsScreen(
                onTabSelected = { navController.navigateToTab(it) },
            )
        }
        composable(
            route = DogFeedRoutes.SCHEDULE_NEW,
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popExitTransition = { detailPopExit },
        ) {
            ScheduleEditorScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = DogFeedRoutes.SCHEDULE_EDIT,
            arguments = listOf(navArgument("scheduleId") { type = NavType.LongType }),
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popExitTransition = { detailPopExit },
        ) {
            // The scheduleId argument reaches ScheduleEditorViewModel via
            // its SavedStateHandle, so the screen needs no extra parameter.
            ScheduleEditorScreen(
                onBack = { navController.popBackStack() },
            )
        }
    }
}
