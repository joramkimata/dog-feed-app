package tz.co.izwebgroup.dogfeed.data.notifications

import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Pure text composition for the feeding reminder (T2.3), kept JVM-testable.
 * The data model has no meal-name field, so the meal is derived from the
 * schedule's time of day: before 11:00 is Breakfast, before 17:00 Lunch,
 * after that Dinner (matches the mockup labels for the seed schedules).
 */
object ReminderTexts {

    fun mealLabel(timeOfDay: LocalTime): String = when {
        timeOfDay.isBefore(LocalTime.of(11, 0)) -> "Breakfast"
        timeOfDay.isBefore(LocalTime.of(17, 0)) -> "Lunch"
        else -> "Dinner"
    }

    /** "Bella · Dinner · 180 g" — the mockup's title line. */
    fun reminderTitle(petName: String, timeOfDay: LocalTime, portionGrams: Int): String =
        "$petName · ${mealLabel(timeOfDay)} · $portionGrams g"

    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    /** "Scheduled for 18:00" — the notification body line. */
    fun reminderBody(timeOfDay: LocalTime): String =
        "Scheduled for ${timeOfDay.format(timeFormatter)}"
}
