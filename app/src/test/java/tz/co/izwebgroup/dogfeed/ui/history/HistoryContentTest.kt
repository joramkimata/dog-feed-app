package tz.co.izwebgroup.dogfeed.ui.history

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.domain.epochMillis
import tz.co.izwebgroup.dogfeed.domain.feedingLog
import tz.co.izwebgroup.dogfeed.domain.schedule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/**
 * Pure tests for the History screen's display layer: day grouping and the
 * per-row display model (mockup 03_history.png).
 */
class HistoryContentTest {

    // Monday, Dec 21 2026 — matches the mockup's Today / Yesterday /
    // "Sunday, Dec 20" group labels.
    private val today = LocalDate.of(2026, 12, 21)

    private val bella = Pet(id = 1L, name = "Bella", photoUri = null, notes = null)

    private fun log(
        id: Long,
        date: LocalDate,
        hour: Int,
        minute: Int = 0,
        status: FeedingStatus = FeedingStatus.FED,
        scheduleId: Long? = null,
        petId: Long = 1L,
    ) = feedingLog(
        id = id,
        scheduleId = scheduleId,
        petId = petId,
        plannedAt = epochMillis(date, LocalTime.of(hour, minute)),
        status = status,
    )

    @Test
    fun `groups by day, newest first, with Today and Yesterday labels`() {
        val groups = HistoryGrouper.group(
            listOf(
                log(1, today.minusDays(2), 7),
                log(2, today.minusDays(1), 18),
                log(3, today, 7),
            ),
            today,
        )

        assertEquals(listOf("Today", "Yesterday", "Saturday, Dec 19"), groups.map { it.label })
    }

    @Test
    fun `rows within a day are chronological even when input is newest first`() {
        val groups = HistoryGrouper.group(
            listOf(
                log(3, today, 18),
                log(1, today, 7),
                log(2, today, 12, 30),
            ),
            today,
        )

        assertEquals(
            listOf("07:00", "12:30", "18:00"),
            groups.single().rows.map { HistoryGrouper.timeLabel(it.plannedAt) },
        )
    }

    @Test
    fun `time label uses the 24-hour clock`() {
        assertEquals(
            "07:30",
            HistoryGrouper.timeLabel(epochMillis(today, LocalTime.of(7, 30))),
        )
    }

    @Test
    fun `meal title derives from the planned time of day`() {
        val lookup = HistoryLookup(petsById = mapOf(1L to bella))

        assertEquals("Breakfast", HistoryRows.build(log(1, today, 7, 30), lookup).title)
        assertEquals("Lunch", HistoryRows.build(log(2, today, 12, 30), lookup).title)
        assertEquals("Dinner", HistoryRows.build(log(3, today, 18, 0), lookup).title)
    }

    @Test
    fun `subtitle joins pet name and scheduled portion`() {
        val lookup = HistoryLookup(
            petsById = mapOf(1L to bella),
            schedulesById = mapOf(
                10L to schedule(
                    id = 10L,
                    petId = 1L,
                    timeOfDay = LocalTime.of(7, 30),
                    portionGrams = 180,
                ),
            ),
        )

        val row = HistoryRows.build(log(1, today, 7, 30, scheduleId = 10L), lookup)

        assertEquals("07:30", row.time)
        assertEquals("Breakfast", row.title)
        assertEquals("Bella · 180 g", row.subtitle)
    }

    @Test
    fun `a log whose schedule was deleted keeps its row with just the pet name`() {
        val lookup = HistoryLookup(petsById = mapOf(1L to bella))

        // scheduleId nulled by the FK SET NULL, and an id that no longer resolves.
        assertEquals(
            "Bella",
            HistoryRows.build(log(1, today, 7, 30, scheduleId = null), lookup).subtitle,
        )
        assertEquals(
            "Bella",
            HistoryRows.build(log(2, today, 7, 30, scheduleId = 99L), lookup).subtitle,
        )
    }

    @Test
    fun `a treats schedule renders the mockup's Treat row`() {
        val lookup = HistoryLookup(
            petsById = mapOf(1L to bella),
            schedulesById = mapOf(
                11L to schedule(
                    id = 11L,
                    petId = 1L,
                    timeOfDay = LocalTime.of(22, 0),
                    foodType = FoodType.TREATS,
                ),
            ),
        )

        val row = HistoryRows.build(log(1, today, 22, 0, scheduleId = 11L), lookup)

        assertEquals("Treat", row.title)
        assertEquals("Bella · 1 treat", row.subtitle)
    }

    @Test
    fun `status maps one-to-one including missed`() {
        val lookup = HistoryLookup()

        assertEquals(
            HistoryRowStatus.FED,
            HistoryRows.build(log(1, today, 7, status = FeedingStatus.FED), lookup).status,
        )
        assertEquals(
            HistoryRowStatus.SKIPPED,
            HistoryRows.build(log(2, today, 7, status = FeedingStatus.SKIPPED), lookup).status,
        )
        assertEquals(
            HistoryRowStatus.LATE,
            HistoryRows.build(log(3, today, 7, status = FeedingStatus.LATE), lookup).status,
        )
        assertEquals(
            HistoryRowStatus.MISSED,
            HistoryRows.build(log(4, today, 7, status = FeedingStatus.MISSED), lookup).status,
        )
    }
}
