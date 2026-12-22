package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.dao.TimelineEntry
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.domain.model.TimelineStatus
import tz.co.izwebgroup.dogfeed.domain.usecase.ObserveTodayTimeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/**
 * Tests the pure companion merge [ObserveTodayTimeline.buildTodayTimeline]
 * directly; the Flow plumbing around it is exercised by the DAO/repository
 * tests instead.
 */
class ObserveTodayTimelineTest {

    private val today = LocalDate.of(2026, 12, 21) // Monday, bit = 1 shl 1

    private fun build(
        entries: List<TimelineEntry> = emptyList(),
        schedules: List<FeedingSchedule> = emptyList(),
        day: LocalDate = today,
    ) = ObserveTodayTimeline.buildTodayTimeline(entries, schedules, day)

    @Test
    fun `an enabled schedule matching today produces one upcoming row`() {
        val items = build(schedules = listOf(schedule(id = 7L, timeOfDay = LocalTime.of(8, 0))))

        assertEquals(1, items.size)
        val item = items.single()
        assertEquals(TimelineStatus.UPCOMING, item.status)
        assertEquals(epochMillis(today, LocalTime.of(8, 0)), item.plannedAtMillis)
        assertNull(item.logId)
        assertNull(item.note)
        assertEquals(7L, item.scheduleId)
        assertEquals(1L, item.petId)
        assertEquals(200, item.portionGrams)
        assertEquals(FoodType.DRY, item.foodType)
    }

    @Test
    fun `a disabled schedule produces no row today`() {
        val items = build(
            schedules = listOf(schedule(id = 7L, enabled = false)),
        )
        assertTrue(items.isEmpty())
    }

    @Test
    fun `a schedule whose weekday does not match produces no row`() {
        // Monday today; the schedule repeats on Sunday only (bit 0).
        val items = build(
            schedules = listOf(schedule(id = 7L, repeatDays = SUNDAY_BIT)),
        )
        assertTrue(items.isEmpty())
    }

    @Test
    fun `sunday uses bit zero`() {
        val sunday = LocalDate.of(2026, 12, 20)
        val items = build(
            schedules = listOf(schedule(id = 7L, repeatDays = SUNDAY_BIT)),
            day = sunday,
        )
        assertEquals(1, items.size)
        assertEquals(TimelineStatus.UPCOMING, items.single().status)
        assertEquals(epochMillis(sunday, LocalTime.of(8, 0)), items.single().plannedAtMillis)
    }

    @Test
    fun `a matching log replaces the occurrence with the stored row`() {
        val planned = epochMillis(today, LocalTime.of(7, 30))
        val entry = timelineEntry(
            log = feedingLog(
                id = 42L,
                scheduleId = 7L,
                petId = 1L,
                plannedAt = planned,
                status = FeedingStatus.LATE,
                actualAt = planned + 600_000,
                note = "slow morning",
            ),
            petName = "Bella",
            petPhotoUri = "content://photo/1",
            // The timeline JOIN carries the schedule's portion and food type.
            schedulePortionGrams = 200,
            scheduleFoodType = FoodType.DRY,
        )

        val items = build(
            entries = listOf(entry),
            schedules = listOf(schedule(id = 7L, timeOfDay = LocalTime.of(8, 0))),
        )

        assertEquals(1, items.size)
        val item = items.single()
        assertEquals(TimelineStatus.LATE, item.status)
        assertEquals(42L, item.logId)
        assertEquals(planned, item.plannedAtMillis)
        assertEquals(7L, item.scheduleId)
        assertEquals("Bella", item.petName)
        assertEquals("content://photo/1", item.petPhotoUri)
        assertEquals("slow morning", item.note)
        assertEquals(200, item.portionGrams)
        assertEquals(FoodType.DRY, item.foodType)
    }

    @Test
    fun `a log with no schedule is kept as a stored row`() {
        val planned = epochMillis(today, LocalTime.of(7, 30))
        val entry = timelineEntry(
            log = feedingLog(id = 42L, scheduleId = null, plannedAt = planned),
        )

        val items = build(entries = listOf(entry))

        assertEquals(1, items.size)
        val item = items.single()
        assertEquals(TimelineStatus.FED, item.status)
        assertEquals(42L, item.logId)
        assertNull(item.scheduleId)
    }

    @Test
    fun `a log for a deleted schedule is kept as a stored row`() {
        val entry = timelineEntry(
            log = feedingLog(
                id = 42L,
                scheduleId = 999L, // schedule no longer exists
                plannedAt = epochMillis(today, LocalTime.of(7, 30)),
            ),
        )

        val items = build(entries = listOf(entry), schedules = listOf(schedule(id = 7L)))

        assertEquals(2, items.size)
        val stored = items.first { it.logId == 42L }
        assertEquals(TimelineStatus.FED, stored.status)
        assertEquals(999L, stored.scheduleId)
        assertEquals(TimelineStatus.UPCOMING, items.single { it.logId == null }.status)
    }

    @Test
    fun `a log for a schedule disabled today is kept but adds no upcoming row`() {
        val entry = timelineEntry(
            log = feedingLog(
                id = 42L,
                scheduleId = 7L,
                plannedAt = epochMillis(today, LocalTime.of(7, 30)),
                status = FeedingStatus.FED,
            ),
        )

        val items = build(
            entries = listOf(entry),
            schedules = listOf(schedule(id = 7L, enabled = false)),
        )

        assertEquals(1, items.size)
        assertEquals(42L, items.single().logId)
    }

    @Test
    fun `a log for a wrong-weekday schedule is kept as a stored row`() {
        val entry = timelineEntry(
            log = feedingLog(
                id = 42L,
                scheduleId = 7L,
                plannedAt = epochMillis(today, LocalTime.of(7, 30)),
            ),
        )

        val items = build(
            entries = listOf(entry),
            schedules = listOf(schedule(id = 7L, repeatDays = TUESDAY_BIT)),
        )

        assertEquals(1, items.size)
        assertEquals(TimelineStatus.FED, items.single().status)
        assertEquals(42L, items.single().logId)
    }

    @Test
    fun `two matching schedules with no logs produce two upcoming rows`() {
        val items = build(
            schedules = listOf(
                schedule(id = 7L, timeOfDay = LocalTime.of(6, 0), portionGrams = 50, foodType = FoodType.TREATS),
                schedule(id = 8L, timeOfDay = LocalTime.of(18, 30)),
            ),
        )

        assertEquals(2, items.size)
        assertTrue(items.all { it.status == TimelineStatus.UPCOMING })
        assertEquals(7L, items[0].scheduleId)
        assertEquals(FoodType.TREATS, items[0].foodType)
        assertEquals(8L, items[1].scheduleId)
    }

    @Test
    fun `result is sorted ascending by planned time across stored and derived rows`() {
        val earlyLog = epochMillis(today, LocalTime.of(5, 0))
        val entry = timelineEntry(
            log = feedingLog(id = 42L, scheduleId = 7L, plannedAt = earlyLog),
        )

        val items = build(
            entries = listOf(entry),
            schedules = listOf(
                schedule(id = 7L, timeOfDay = LocalTime.of(8, 0)),
                schedule(id = 8L, timeOfDay = LocalTime.of(6, 0)),
                schedule(id = 9L, timeOfDay = LocalTime.of(18, 30)),
            ),
        )

        assertEquals(
            listOf(earlyLog, epochMillis(today, LocalTime.of(6, 0)), epochMillis(today, LocalTime.of(18, 30))),
            items.map { it.plannedAtMillis },
        )
    }
}
