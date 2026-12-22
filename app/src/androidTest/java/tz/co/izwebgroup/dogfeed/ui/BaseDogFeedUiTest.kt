package tz.co.izwebgroup.dogfeed.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import dagger.hilt.android.testing.HiltAndroidRule
import org.junit.Before
import org.junit.Rule
import tz.co.izwebgroup.dogfeed.MainActivity
import tz.co.izwebgroup.dogfeed.data.local.DogFeedDatabase
import javax.inject.Inject

/**
 * Shared scaffolding for the on-device Compose UI tests (TASK-19).
 *
 * Each test launches the real [MainActivity] under
 * [dagger.hilt.android.testing.HiltTestApplication] (wired by
 * [tz.co.izwebgroup.dogfeed.DogFeedTestRunner]), so the screen reads the same
 * [DogFeedDatabase] singleton the test injects and seeds. [baseSetUp] wipes the
 * tables first so tests stay isolated even though the file-backed database
 * outlives a single test.
 *
 * The screens are driven entirely by Room-backed flows, so seeded data lands
 * asynchronously; [awaitText]/[awaitContentDescription] poll the semantics tree
 * instead of sleeping.
 *
 * Concrete subclasses carry [@HiltAndroidTest] and
 * [@RunWith][androidx.test.ext.junit.runners.AndroidJUnit4]; Hilt resolves the
 * generated component from the concrete runtime class, so the annotations
 * cannot live on this abstract base alone.
 */
abstract class BaseDogFeedUiTest {

    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Inject
    lateinit var database: DogFeedDatabase

    @Before
    fun baseSetUp() {
        hiltRule.inject()
        resetDatabase()
    }

    /** Removes every row (children first so FKs never block the delete). */
    protected fun resetDatabase() {
        val db = database.openHelper.writableDatabase
        db.execSQL("DELETE FROM feeding_logs")
        db.execSQL("DELETE FROM feeding_schedules")
        db.execSQL("DELETE FROM pets")
    }

    /** Waits until at least one node carries [text] exactly. */
    protected fun awaitText(text: String) {
        composeTestRule.waitUntil(AWAIT_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Waits until at least one node carries [description]. */
    protected fun awaitContentDescription(description: String) {
        composeTestRule.waitUntil(AWAIT_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithContentDescription(description)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    protected companion object {
        const val AWAIT_TIMEOUT_MS = 5_000L
    }
}
