package tz.co.izwebgroup.dogfeed.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import tz.co.izwebgroup.dogfeed.ui.components.DogFeedTab

/** Route strings for the four bottom-nav tabs and the detail destinations. */
object DogFeedRoutes {
    const val HOME = "home"
    const val PETS = "pets"
    const val HISTORY = "history"
    const val SETTINGS = "settings"

    const val SCHEDULE_NEW = "scheduleEditor"
    const val SCHEDULE_EDIT = "scheduleEditor/{scheduleId}"
    fun scheduleEditor(scheduleId: Long? = null): String =
        scheduleId?.let { "scheduleEditor/$it" } ?: SCHEDULE_NEW

    const val PET_NEW = "petEditor"
    const val PET_EDIT = "petEditor/{petId}"
    fun petEditor(petId: Long? = null): String =
        petId?.let { "petEditor/$it" } ?: PET_NEW

    const val LOG_SHEET = "logSheet"
}

/** Standard bottom-nav tab switching: single top instance, saved + restored state. */
fun NavController.navigateToTab(tab: DogFeedTab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

val DogFeedTab.route: String
    get() = when (this) {
        DogFeedTab.HOME -> DogFeedRoutes.HOME
        DogFeedTab.PETS -> DogFeedRoutes.PETS
        DogFeedTab.HISTORY -> DogFeedRoutes.HISTORY
        DogFeedTab.SETTINGS -> DogFeedRoutes.SETTINGS
    }
