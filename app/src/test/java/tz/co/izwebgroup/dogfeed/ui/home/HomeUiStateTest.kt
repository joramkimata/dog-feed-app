package tz.co.izwebgroup.dogfeed.ui.home

import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.domain.ALL_DAYS
import tz.co.izwebgroup.dogfeed.domain.SUNDAY_BIT
import tz.co.izwebgroup.dogfeed.domain.TUESDAY_BIT
import tz.co.izwebgroup.dogfeed.domain.WEDNESDAY_BIT
import tz.co.izwebgroup.dogfeed.domain.model.NextFeed
import tz.co.izwebgroup.dogfeed.domain.model.TimelineItem
import tz.co.izwebgroup.dogfeed.domain.model.TimelineStatus
import tz.co.izwebgroup.dogfeed.domain.schedule
import tz.co.izwebgroup.dogfeed.ui.home.HomeUiState.Companion.countdownTextFrom
import tz.co.izwebgroup.dogfeed.ui.home.HomeUiState.Companion.foodLabel
import tz.co.izwebgroup.dogfeed.ui.home.HomeUiState.Companion.formatTime
import tz.co.izwebgroup.dogfeed.ui.home.HomeUiState.Companion.heroDetailLine
import tz.co.izwebgroup.dogfeed.ui.home.HomeUiState.Companion.repeatLabel
import tz.co.izwebgroup.dogfeed.ui.home.HomeUiState.Companion.ringProgressFrom
import tz.co.izwebgroup.dogfeed.ui.home.HomeUiState.Companion.rowSubLine
import tz.co.izwebgroup.dogfeed.ui.home.HomeUiState.Companion.rowTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Pure derivations behind the Home dashboard (mockup 01); no Android, no device. */
class HomeUiStateTest {

    private val dog = Pet(id = 1L, name = "Bella", photoUri = null, notes = null)
    private val dinner = schedule(
        id = 3L,
        timeOfDay = LocalTime.of(18, 0),
        portionGrams = 180,
        foodType = FoodType.DRY,
    )

    // region countdown text

    @Test
    fun `countdown formats hours and minutes like the mockup`() {
        val now = LocalDateTime.of(2026, 12, 21, 15, 45)
        assertEquals("in 2 h 15 min", countdownTextFrom(now, now.plusHours(2).plusMinutes(15)))
    }

    @Test
    fun `countdown drops the minutes when zero and the hours when under one`() {
        val now = LocalDateTime.of(2026, 12, 21, 15, 0)
        assertEquals("in 3 h", countdownTextFrom(now, now.plusHours(3)))
        assertEquals("in 45 min", countdownTextFrom(now, now.plusMinutes(45)))
    }

    @Test
    fun `countdown rolls over to days past 24 hours`() {
        val now = LocalDateTime.of(2026, 12, 21, 8, 0)
        assertEquals("in 1 d 2 h", countdownTextFrom(now, now.plusDays(1).plusHours(2)))
        assertEquals("in 2 d", countdownTextFrom(now, now.plusDays(2)))
    }

    @Test
    fun `countdown says Now once the occurrence is due or past`() {
        val now = LocalDateTime.of(2026, 12, 21, 18, 0)
        assertEquals("Now", countdownTextFrom(now, now))
        assertEquals("Now", countdownTextFrom(now, now.minusMinutes(5)))
        // Under a minute left still reads "Now" rather than "in 0 min".
        assertEquals("Now", countdownTextFrom(now, now.plusSeconds(30)))
    }

    // endregion

    // region hero ring

    @Test
    fun `ring progress is the elapsed fraction of the feeding interval`() {
        // Daily 07:30 schedule: next occurrence tomorrow 07:30, previous today 07:30.
        val nextAt = LocalDateTime.of(2026, 12, 22, 7, 30)
        val feed = NextFeed(schedule = dinner.copy(timeOfDay = LocalTime.of(7, 30)), pet = dog, nextAt = nextAt)

        // Before the previous occurrence: clamped to 0.
        assertEquals(0f, ringProgressFrom(feed, LocalDateTime.of(2026, 12, 21, 7, 0)), 0.001f)
        // Interval is yesterday 07:30 -> tomorrow 07:30; 19:30 is its midpoint.
        assertEquals(0.5f, ringProgressFrom(feed, LocalDateTime.of(2026, 12, 21, 19, 30)), 0.001f)
        assertEquals(1f, ringProgressFrom(feed, nextAt), 0.001f)
        assertEquals(1f, ringProgressFrom(feed, nextAt.plusHours(1)), 0.001f)
    }

    @Test
    fun `ring progress spans a full week for a weekly schedule`() {
        // Tuesdays and Fridays at 18:00: next Friday, previous Tuesday -> 3-day interval.
        val weekly = schedule(
            id = 9L,
            timeOfDay = LocalTime.of(18, 0),
            repeatDays = TUESDAY_BIT or (1 shl 5), // Tuesday | Friday
        )
        val nextFriday = LocalDate.of(2026, 12, 25) // a Friday
        assertEquals(5, nextFriday.dayOfWeek.value)
        val feed = NextFeed(schedule = weekly, pet = dog, nextAt = nextFriday.atTime(18, 0))
        // Interval: Tue 12-22 18:00 -> Fri 12-25 18:00 (72 h); its midpoint is Thu 06:00.
        val midpoint = LocalDateTime.of(2026, 12, 24, 6, 0)

        assertEquals(0.5f, ringProgressFrom(feed, midpoint), 0.001f)
    }

    @Test
    fun `feeding time near is true when due or in the last 15 percent of the interval`() {
        val nextAt = LocalDateTime.of(2026, 12, 21, 18, 0)
        val feed = NextFeed(schedule = dinner, pet = dog, nextAt = nextAt)

        // No next feeding: nothing can be near.
        assertFalse(HomeUiState(now = nextAt.minusHours(1)).feedingTimeNear)

        // Due (now == nextAt): near.
        assertTrue(HomeUiState(now = nextAt, nextFeed = feed).feedingTimeNear)

        // Daily 18:00 schedule: previous occurrence yesterday 18:00, so the
        // interval is 24 h; 17:15 is ~97% elapsed -> near (ring pulses).
        assertTrue(
            HomeUiState(now = LocalDateTime.of(2026, 12, 21, 17, 15), nextFeed = feed)
                .feedingTimeNear,
        )

        // 10:00 is only ~67% elapsed -> not near.
        assertFalse(
            HomeUiState(now = LocalDateTime.of(2026, 12, 21, 10, 0), nextFeed = feed)
                .feedingTimeNear,
        )
    }

    // endregion

    // region labels

    @Test
    fun `food labels match the mockup wording`() {
        assertEquals("Dry food", foodLabel(FoodType.DRY))
        assertEquals("Wet food", foodLabel(FoodType.WET))
        assertEquals("Raw food", foodLabel(FoodType.RAW))
        assertEquals("Treats", foodLabel(FoodType.TREATS))
    }

    @Test
    fun `repeat labels cover daily single and few days`() {
        assertEquals("Daily", repeatLabel(ALL_DAYS))
        assertEquals("1 day a week", repeatLabel(TUESDAY_BIT))
        assertEquals("3 days a week", repeatLabel(TUESDAY_BIT or WEDNESDAY_BIT or SUNDAY_BIT))
        assertEquals("", repeatLabel(0))
    }

    @Test
    fun `hero detail line combines portion food and repeat`() {
        assertEquals("180 g · Dry food · Daily", heroDetailLine(dinner))
    }

    @Test
    fun `time formatting is 24-hour HH mm in the system zone`() {
        val millis = ZonedDateTime
            .of(LocalDate.of(2026, 12, 21), LocalTime.of(7, 32), ZoneId.systemDefault())
            .toInstant().toEpochMilli()
        assertEquals("07:32", formatTime(millis))
    }

    // endregion

    // region timeline rows

    @Test
    fun `row sub-line shows portion and actual fed time like the mockup`() {
        val fed = item(TimelineStatus.FED, portionGrams = 180)
        val millis = ZonedDateTime
            .of(LocalDate.of(2026, 12, 21), LocalTime.of(7, 32), ZoneId.systemDefault())
            .toInstant().toEpochMilli()
        assertEquals("180 g · Fed at 07:32", rowSubLine(fed, millis))
    }

    @Test
    fun `row sub-line covers skipped upcoming missed and portion-less rows`() {
        assertEquals("120 g · Skipped", rowSubLine(item(TimelineStatus.SKIPPED, 120), null))
        assertEquals("180 g · Upcoming", rowSubLine(item(TimelineStatus.UPCOMING, 180), null))
        assertEquals("180 g · Missed", rowSubLine(item(TimelineStatus.MISSED, 180), null))
        assertEquals("Fed", rowSubLine(item(TimelineStatus.FED, portionGrams = null), null))
        assertEquals(
            "180 g · Fed late at 19:05",
            rowSubLine(
                item(TimelineStatus.LATE, 180),
                ZonedDateTime.of(LocalDate.of(2026, 12, 21), LocalTime.of(19, 5), ZoneId.systemDefault())
                    .toInstant().toEpochMilli(),
            ),
        )
    }

    @Test
    fun `row title carries the pet name only when today spans pets`() {
        val meal = "Breakfast"
        assertEquals(meal, rowTitle(item(TimelineStatus.UPCOMING, 180), showPetName = false))
        assertEquals("Bella · $meal", rowTitle(item(TimelineStatus.UPCOMING, 180), showPetName = true))
    }

    // endregion

    // region state derivations

    @Test
    fun `empty state needs a pet and an enabled schedule`() {
        assertTrue(HomeUiState().isEmpty)
        assertTrue(HomeUiState(pets = listOf(dog)).isEmpty)
        assertTrue(HomeUiState(pets = listOf(dog), schedules = listOf(dinner.copy(enabled = false))).isEmpty)
        assertFalse(HomeUiState(pets = listOf(dog), schedules = listOf(dinner)).isEmpty)
    }

    @Test
    fun `avatar initial is the first pet's uppercase first letter`() {
        assertEquals("B", HomeUiState(pets = listOf(dog)).avatarInitial)
        assertEquals("R", HomeUiState(pets = listOf(dog.copy(name = "  rex"))).avatarInitial)
        assertNull(HomeUiState().avatarInitial)
    }

    @Test
    fun `hero title combines pet and meal from the time of day`() {
        val feed = NextFeed(schedule = dinner, pet = dog, nextAt = LocalDateTime.now().plusHours(2))
        assertEquals("Bella · Dinner", HomeUiState(nextFeed = feed).heroTitle)
        assertEquals("Dinner", HomeUiState(nextFeed = feed.copy(pet = null)).heroTitle)
        assertNull(HomeUiState().heroTitle)
    }

    @Test
    fun `multi pet today tracks distinct pet ids in the timeline`() {
        assertFalse(HomeUiState(timeline = listOf(item(TimelineStatus.FED, 180))).multiPetToday)
        assertTrue(
            HomeUiState(
                timeline = listOf(
                    item(TimelineStatus.FED, 180),
                    item(TimelineStatus.FED, 120).copy(petId = 2L),
                ),
            ).multiPetToday,
        )
    }

    @Test
    fun `streak card shows from one day and names the single pet`() {
        assertFalse(HomeUiState(streakDays = 0).showStreak)
        assertTrue(HomeUiState(streakDays = 1).showStreak)
        assertEquals("7-day streak!", HomeUiState(streakDays = 7).streakTitle)
        assertEquals("1-day streak!", HomeUiState(streakDays = 1).streakTitle)
        assertEquals(
            "Bella has been fed on time every day this week",
            HomeUiState(streakPetName = "Bella").streakSubtitle,
        )
        assertEquals(
            "Fed on time every day this week",
            HomeUiState(streakPetName = null).streakSubtitle,
        )
    }

    // endregion

    private fun item(status: TimelineStatus, portionGrams: Int?) = TimelineItem(
        plannedAtMillis = ZonedDateTime
            .of(LocalDate.of(2026, 12, 21), LocalTime.of(7, 30), ZoneId.systemDefault())
            .toInstant().toEpochMilli(),
        petId = 1L,
        petName = "Bella",
        petPhotoUri = null,
        portionGrams = portionGrams,
        foodType = FoodType.DRY,
        status = status,
        logId = if (status == TimelineStatus.UPCOMING) null else 10L,
        scheduleId = 3L,
        note = null,
    )
}
