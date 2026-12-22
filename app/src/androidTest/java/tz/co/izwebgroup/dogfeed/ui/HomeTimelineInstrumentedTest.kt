package tz.co.izwebgroup.dogfeed.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Home dashboard on-device (TASK-19): with a pet, one daily 18:00 schedule and
 * a FED log for today's occurrence seeded, the hero card resolves the next
 * feeding and the "Today" timeline renders the stored log row.
 *
 * The single all-week 18:00 schedule keeps the hero deterministic: whichever
 * day the suite runs, the next feeding is always Bella's Dinner, so the hero
 * title/detail assertions are wall-clock independent. The timeline row's time,
 * meal and sub-line derive from the seeded plannedAt/actualAt, not from "now".
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class HomeTimelineInstrumentedTest : BaseDogFeedUiTest() {

    @Before
    fun seed() {
        runBlocking {
            val petId = database.petDao().insert(Pet(name = "Bella", photoUri = null, notes = null))
            val scheduleId = database.scheduleDao().insert(
                FeedingSchedule(
                    petId = petId,
                    timeOfDay = LocalTime.of(18, 0),
                    repeatDays = ALL_DAYS,
                    portionGrams = 200,
                    foodType = FoodType.DRY,
                    enabled = true,
                    notes = null,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            val plannedAt = ZonedDateTime
                .of(LocalDate.now(), LocalTime.of(18, 0), ZoneId.systemDefault())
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
    }

    @Test
    fun heroShowsNextFeedingAndTimelineRendersStoredLog() {
        // Hero card: the next feeding is Bella's 18:00 Dinner.
        awaitText("NEXT FEEDING")
        awaitText("Bella · Dinner")
        awaitText("200 g · Dry food · Daily")
        awaitContentDescription("Time until next feeding")

        // Today timeline: the stored FED log renders as a Dinner row.
        awaitText("Today")
        awaitText("Dinner")
        awaitText("200 g · Fed at 18:00")
        awaitText("Fed")
    }

    private companion object {
        const val ALL_DAYS = 0x7F
    }
}
