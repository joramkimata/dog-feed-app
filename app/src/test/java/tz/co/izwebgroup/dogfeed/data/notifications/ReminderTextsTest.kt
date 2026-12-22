package tz.co.izwebgroup.dogfeed.data.notifications

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

/**
 * Text-composition tests for [ReminderTexts] (T2.3). Pure JVM, no Android
 * dependencies: the meal-label boundaries are 11:00 and 17:00, and the title
 * line must match the mockup exactly — including the U+00B7 middle dot with
 * surrounding spaces and the space before the "g" unit.
 */
class ReminderTextsTest {

    @Test
    fun `meal label before eleven am is breakfast`() {
        assertEquals("Breakfast", ReminderTexts.mealLabel(LocalTime.of(0, 0)))
        assertEquals("Breakfast", ReminderTexts.mealLabel(LocalTime.of(10, 59)))
    }

    @Test
    fun `meal label at eleven am is lunch`() {
        // 11:00 is the boundary: not before 11:00, so Lunch.
        assertEquals("Lunch", ReminderTexts.mealLabel(LocalTime.of(11, 0)))
    }

    @Test
    fun `meal label before five pm is lunch`() {
        assertEquals("Lunch", ReminderTexts.mealLabel(LocalTime.of(16, 59)))
    }

    @Test
    fun `meal label at five pm is dinner`() {
        // 17:00 is the boundary: not before 17:00, so Dinner.
        assertEquals("Dinner", ReminderTexts.mealLabel(LocalTime.of(17, 0)))
        assertEquals("Dinner", ReminderTexts.mealLabel(LocalTime.of(23, 30)))
    }

    @Test
    fun `seed schedule times map to the mockup meal labels`() {
        assertEquals("Breakfast", ReminderTexts.mealLabel(LocalTime.of(7, 30)))
        assertEquals("Breakfast", ReminderTexts.mealLabel(LocalTime.of(8, 0)))
        assertEquals("Lunch", ReminderTexts.mealLabel(LocalTime.of(12, 30)))
        assertEquals("Dinner", ReminderTexts.mealLabel(LocalTime.of(18, 0)))
        assertEquals("Dinner", ReminderTexts.mealLabel(LocalTime.of(18, 10)))
    }

    @Test
    fun `reminder title matches the mockup with middle dots`() {
        assertEquals(
            "Bella · Dinner · 180 g",
            ReminderTexts.reminderTitle("Bella", LocalTime.of(18, 0), 180),
        )
    }

    @Test
    fun `reminder body formats the time zero padded`() {
        assertEquals("Scheduled for 18:00", ReminderTexts.reminderBody(LocalTime.of(18, 0)))
        // Zero-padded hour: 07:05 must not render as "7:05".
        assertEquals("Scheduled for 07:05", ReminderTexts.reminderBody(LocalTime.of(7, 5)))
    }
}
