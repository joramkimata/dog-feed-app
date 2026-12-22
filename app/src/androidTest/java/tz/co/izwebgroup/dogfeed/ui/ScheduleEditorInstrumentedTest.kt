package tz.co.izwebgroup.dogfeed.ui

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import java.time.LocalTime

/**
 * Schedule editor on-device (TASK-19): open the editor from Home, fill the form
 * (pet, food type, portion, notes) and save, then assert the row landed in the
 * database — proving the whole editor → ViewModel → UpsertSchedule → Room path
 * works against a real database, not a fake.
 *
 * Defaults exercised implicitly: 18:30 feed time and Mon–Fri repeat days, so the
 * assertions pin those too. The pet is required (the form blocks save without
 * one), so the dropdown pick is the load-bearing interaction.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class ScheduleEditorInstrumentedTest : BaseDogFeedUiTest() {

    private var petId: Long = 0L

    @Before
    fun seed() {
        runBlocking {
            petId = database.petDao().insert(Pet(name = "Bella", photoUri = null, notes = null))
        }
    }

    @Test
    fun fillingTheEditorPersistsTheSchedule() {
        // Open the editor from the Home top-bar action.
        awaitContentDescription("New feeding")
        composeTestRule.onNodeWithContentDescription("New feeding").performClick()

        // Editor chrome is up.
        awaitText("Feed time")
        awaitText("Save schedule")

        // Pick the pet through the dropdown.
        composeTestRule.onNodeWithText("Choose a pet").performClick()
        awaitText("Bella")
        composeTestRule.onNodeWithText("Bella").performClick()

        // Switch food type to Wet and bump the portion 180 -> 190 g.
        composeTestRule.onNodeWithText("Wet").performClick()
        composeTestRule.onNodeWithContentDescription("Increase portion by 10 grams").performClick()

        // Type a prep note into the only editable field on the screen.
        composeTestRule.onNode(hasSetTextAction()).performTextInput("Soak before serving")

        // Save; the editor pops back to Home once the row is committed.
        composeTestRule.onNodeWithText("Save schedule").performClick()
        awaitText("NEXT FEEDING")

        runBlocking {
            val schedule = database.scheduleDao().observeAll().first().single()
            assertEquals(petId, schedule.petId)
            assertEquals(LocalTime.of(18, 30), schedule.timeOfDay)
            assertEquals(FoodType.WET, schedule.foodType)
            assertEquals(190, schedule.portionGrams)
            assertEquals("Soak before serving", schedule.notes)
            assertEquals(WEEKDAYS, schedule.repeatDays)
            assertTrue(schedule.enabled)
            assertTrue(schedule.createdAt > 0)
        }
    }

    private companion object {
        /** bit0=Sun … bit6=Sat; the editor's Mon–Fri default is 0b0111110. */
        const val WEEKDAYS = 0b0111110
    }
}
