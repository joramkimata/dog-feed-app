package tz.co.izwebgroup.dogfeed.ui.home

import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import tz.co.izwebgroup.dogfeed.data.notifications.ReminderTexts
import tz.co.izwebgroup.dogfeed.domain.NextTriggerCalculator
import tz.co.izwebgroup.dogfeed.domain.model.NextFeed
import tz.co.izwebgroup.dogfeed.domain.model.TimelineItem
import tz.co.izwebgroup.dogfeed.domain.model.TimelineStatus
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Immutable snapshot of everything the Home dashboard (mockup 01) renders.
 * Every display string is derived here as a pure function of the inputs, so
 * the composables stay thin and the formatting is unit-testable off-device.
 */
data class HomeUiState(
    val now: LocalDateTime = LocalDateTime.now(),
    val nextFeed: NextFeed? = null,
    val timeline: List<TimelineItem> = emptyList(),
    val pets: List<Pet> = emptyList(),
    val schedules: List<FeedingSchedule> = emptyList(),
    /** logId -> actual feeding time for today's stored logs with one. */
    val actualAtByLogId: Map<Long, Long> = emptyMap(),
    val streakDays: Int = 0,
    /** Name of the only pet, when the app tracks exactly one (mockup card is pet-specific). */
    val streakPetName: String? = null,
) {
    /** Nothing to dashboard yet: no pets at all, or no enabled schedule to feed by. */
    val isEmpty: Boolean
        get() = pets.isEmpty() || schedules.none { it.enabled }

    /** App-bar avatar letter: the first pet's initial; null hides the avatar. */
    val avatarInitial: String?
        get() = pets.firstOrNull()?.name?.trim()?.firstOrNull()?.uppercaseChar()?.toString()

    /** "Bella · Dinner" (mockup hero title); meal alone when the pet row vanished. */
    val heroTitle: String?
        get() {
            val feed = nextFeed ?: return null
            val meal = ReminderTexts.mealLabel(feed.schedule.timeOfDay)
            val petName = feed.pet?.name?.trim().orEmpty()
            return if (petName.isEmpty()) meal else "$petName · $meal"
        }

    /** "180 g · Dry food · Daily" (mockup hero detail line). */
    val heroDetail: String?
        get() = nextFeed?.let { heroDetailLine(it.schedule) }

    /** "in 2 h 15 min" (mockup hero countdown); "Now" once the occurrence is due. */
    val countdownText: String
        get() = nextFeed?.let { countdownTextFrom(now, it.nextAt) }.orEmpty()

    /** Hero ring arc: fraction of the interval since the previous occurrence already elapsed. */
    val ringProgress: Float
        get() = nextFeed?.let { ringProgressFrom(it, now) } ?: 0f

    /**
     * True when the next feeding is due or within the last 15% of its
     * interval — the hero ring pulses gently then (TASK-20 motion pass).
     */
    val feedingTimeNear: Boolean
        get() {
            val feed = nextFeed ?: return false
            return !now.isBefore(feed.nextAt) || ringProgress >= 0.85f
        }

    /** True when today's rows span more than one pet; row titles then carry the pet name. */
    val multiPetToday: Boolean
        get() = timeline.mapTo(mutableSetOf()) { it.petId }.size > 1

    val showStreak: Boolean
        get() = streakDays >= 1

    val streakTitle: String
        get() = "$streakDays-day streak!"

    val streakSubtitle: String
        get() = streakPetName
            ?.let { "$it has been fed on time every day this week" }
            ?: "Fed on time every day this week"

    companion object {
        private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        private const val ALL_DAYS_MASK = 0x7F

        fun countdownTextFrom(now: LocalDateTime, nextAt: LocalDateTime): String {
            val remaining = Duration.between(now, nextAt)
            if (remaining.isZero || remaining.isNegative) return "Now"
            val totalMinutes = remaining.toMinutes()
            if (totalMinutes < 1) return "Now"
            if (totalMinutes < 60) return "in $totalMinutes min"
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            if (hours < 24) {
                return if (minutes == 0L) "in $hours h" else "in $hours h $minutes min"
            }
            val days = hours / 24
            val restHours = hours % 24
            return if (restHours == 0L) "in $days d" else "in $days d $restHours h"
        }

        /**
         * Arc fraction for the hero ring: how much of the gap between this
         * occurrence and the previous one has elapsed. Falls back to 0 when
         * the previous occurrence cannot be identified (first-ever feeding).
         */
        fun ringProgressFrom(feed: NextFeed, now: LocalDateTime): Float {
            if (!now.isBefore(feed.nextAt)) return 1f
            val previous = NextTriggerCalculator
                .pastOccurrencesBefore(feed.schedule, feed.nextAt)
                .firstOrNull()
                ?: return 0f
            val totalNanos = Duration.between(previous, feed.nextAt).toNanos()
            if (totalNanos <= 0L) return 0f
            val elapsed = Duration.between(previous, now).toNanos().toDouble()
            return (elapsed / totalNanos).toFloat().coerceIn(0f, 1f)
        }

        fun heroDetailLine(schedule: FeedingSchedule): String = buildString {
            append("${schedule.portionGrams} g")
            foodLabel(schedule.foodType)?.let { append(" · $it") }
            append(" · ${repeatLabel(schedule.repeatDays)}")
        }

        fun foodLabel(foodType: FoodType): String = when (foodType) {
            FoodType.DRY -> "Dry food"
            FoodType.WET -> "Wet food"
            FoodType.RAW -> "Raw food"
            FoodType.TREATS -> "Treats"
        }

        fun repeatLabel(repeatDays: Int): String {
            val days = Integer.bitCount(repeatDays and ALL_DAYS_MASK)
            return when {
                days == 0 -> ""
                days == 7 -> "Daily"
                days == 1 -> "1 day a week"
                else -> "$days days a week"
            }
        }

        fun formatTime(millis: Long): String =
            Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFormatter)

        /** Row title: "Breakfast", or "Bella · Breakfast" when today spans pets. */
        fun rowTitle(item: TimelineItem, showPetName: Boolean): String {
            val meal = ReminderTexts.mealLabel(
                Instant.ofEpochMilli(item.plannedAtMillis)
                    .atZone(ZoneId.systemDefault()).toLocalTime(),
            )
            val petName = item.petName.trim()
            return if (showPetName && petName.isNotEmpty()) "$petName · $meal" else meal
        }

        /** "180 g · Fed at 07:32" — portion and outcome, the mockup sub-line. */
        fun rowSubLine(item: TimelineItem, actualAtMillis: Long?): String {
            val parts = mutableListOf<String>()
            item.portionGrams?.let { parts += "${it} g" }
            parts += when (item.status) {
                TimelineStatus.FED ->
                    actualAtMillis?.let { "Fed at ${formatTime(it)}" } ?: "Fed"
                TimelineStatus.SKIPPED -> "Skipped"
                TimelineStatus.LATE ->
                    actualAtMillis?.let { "Fed late at ${formatTime(it)}" } ?: "Late"
                TimelineStatus.MISSED -> "Missed"
                TimelineStatus.UPCOMING -> "Upcoming"
            }
            return parts.joinToString(" · ")
        }
    }
}
