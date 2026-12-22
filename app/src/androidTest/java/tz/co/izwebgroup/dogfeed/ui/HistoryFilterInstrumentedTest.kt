package tz.co.izwebgroup.dogfeed.ui

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * History filter on-device (TASK-19): seed two pets with a FED log each today,
 * open History (All shows both pets' rows), then select Bella's chip and assert
 * the visible set narrows to Bella alone — exercising the chip → filter →
 * paged-query path against a real database.
 *
 * Logs are tied to real schedules (not ad-hoc) so each row renders a stable
 * "<Pet> · <portion> g" subtitle and a meal title; the subtitles are what the
 * assertions key off, which keeps them independent of the run-time clock.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class HistoryFilterInstrumentedTest : BaseDogFeedUiTest() {

    @Before
    fun seed() {
        runBlocking {
            val bellaId = database.petDao().insert(Pet(name = "Bella", photoUri = null, notes = null))
            val maxX = database.petDao().insert(Pet(name = "Max", photoUri = null, notes = null))

            val bellaScheduleId = insertSchedule(bellaId, LocalTime.of(8, 0), portionGrams = 150)
            val maxScheduleId = insertSchedule(maxX, LocalTime.of(12, 0), portionGrams = 160)

            insertLog(bellaScheduleId, bellaId, LocalTime.of(8, 0))
            insertLog(maxScheduleId, maxX, LocalTime.of(12, 0))
        }
    }

    @Test
    fun selectingAPetChipNarrowsTheVisibleRows() {
        // Bottom-nav into History.
        composeTestRule.onNodeWithText("History").performClick()

        // All filter: both pets' rows are visible.
        awaitText("Bella · 150 g")
        awaitText("Max · 160 g")

        // Select Bella's chip; Max's row drops out, Bella's stays.
        composeTestRule.onNodeWithText("Bella").performClick()
        composeTestRule.waitUntil(AWAIT_TIMEOUT_MS) {
            val subtitles = composeTestRule.onAllNodesWithText("Bella · 150 g")
                .fetchSemanticsNodes()
            val maxGone = composeTestRule.onAllNodesWithText("Max · 160 g")
                .fetchSemanticsNodes().isEmpty()
            subtitles.isNotEmpty() && maxGone
        }
        // Sanity: Bella's row is still there after the filter switch.
        composeTestRule.onNodeWithText("Bella · 150 g").assertExists()
    }

    private suspend fun insertSchedule(petId: Long, time: LocalTime, portionGrams: Int): Long =
        database.scheduleDao().insert(
            FeedingSchedule(
                petId = petId,
                timeOfDay = time,
                repeatDays = ALL_DAYS,
                portionGrams = portionGrams,
                foodType = FoodType.DRY,
                enabled = true,
                notes = null,
                createdAt = System.currentTimeMillis(),
            ),
        )

    private suspend fun insertLog(scheduleId: Long, petId: Long, time: LocalTime) {
        val plannedAt = ZonedDateTime
            .of(LocalDate.now(), time, ZoneId.systemDefault())
            .toInstant().toEpochMilli()
        database.logDao().insert(
            FeedingLog(
                scheduleId = scheduleId,
                petId = petId,
                plannedAt = plannedAt,
                actualAt = plannedAt,
                status = FeedingStatus.FED,
                note = null,
            ),
        )
    }

    private companion object {
        const val ALL_DAYS = 0x7F
    }
}
