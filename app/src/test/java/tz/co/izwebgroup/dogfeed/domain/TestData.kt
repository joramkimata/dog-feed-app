package tz.co.izwebgroup.dogfeed.domain

import tz.co.izwebgroup.dogfeed.data.local.dao.TimelineEntry
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Builders and date helpers shared by the domain tests. Instants are always
 * built through [ZoneId.systemDefault()] because the production code
 * (StreakCalculator, the use cases) interprets epoch millis the same way, so
 * the tests pass in any host timezone.
 */

/** All seven weekday bits set (bit 0 = Sunday ... bit 6 = Saturday). */
const val ALL_DAYS: Int = 0x7F

/** Bit for Monday (DayOfWeek.MONDAY.value = 1, so 1 shl 1). */
const val MONDAY_BIT: Int = 1 shl 1

/** Bit for Sunday (DayOfWeek.SUNDAY.value = 7, 7 % 7 = 0). */
const val SUNDAY_BIT: Int = 1

/** Bit for Tuesday. */
const val TUESDAY_BIT: Int = 1 shl 2

/** Bit for Wednesday. */
const val WEDNESDAY_BIT: Int = 1 shl 3

/** Epoch millis for a local date+time, interpreted in the system zone. */
fun epochMillis(date: LocalDate, time: LocalTime): Long =
    ZonedDateTime.of(date, time, ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Epoch millis for a local datetime, interpreted in the system zone. */
fun millisOf(dateTime: LocalDateTime): Long =
    dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun feedingLog(
    id: Long = 0,
    scheduleId: Long? = null,
    petId: Long = 1L,
    plannedAt: Long,
    status: FeedingStatus = FeedingStatus.FED,
    actualAt: Long? = null,
    note: String? = null,
): FeedingLog = FeedingLog(
    id = id,
    scheduleId = scheduleId,
    petId = petId,
    plannedAt = plannedAt,
    actualAt = actualAt,
    status = status,
    note = note,
)

/** FED log at noon on [date], for streak-style day grouping. */
fun logOnDay(
    date: LocalDate,
    status: FeedingStatus = FeedingStatus.FED,
    petId: Long = 1L,
    id: Long = 0,
): FeedingLog = feedingLog(
    id = id,
    petId = petId,
    plannedAt = epochMillis(date, LocalTime.NOON),
    status = status,
)

fun schedule(
    id: Long = 1L,
    petId: Long = 1L,
    timeOfDay: LocalTime = LocalTime.of(8, 0),
    repeatDays: Int = ALL_DAYS,
    portionGrams: Int = 200,
    foodType: FoodType = FoodType.DRY,
    enabled: Boolean = true,
    /** 0 = the legacy/seeded "predates the createdAt column" sentinel. */
    createdAt: Long = 0,
): FeedingSchedule = FeedingSchedule(
    id = id,
    petId = petId,
    timeOfDay = timeOfDay,
    repeatDays = repeatDays,
    portionGrams = portionGrams,
    foodType = foodType,
    enabled = enabled,
    createdAt = createdAt,
)

fun timelineEntry(
    log: FeedingLog,
    petName: String = "Rex",
    petPhotoUri: String? = null,
    scheduleTimeOfDay: LocalTime? = null,
    schedulePortionGrams: Int? = null,
    scheduleFoodType: FoodType? = null,
): TimelineEntry = TimelineEntry(
    log = log,
    petName = petName,
    petPhotoUri = petPhotoUri,
    scheduleTimeOfDay = scheduleTimeOfDay,
    schedulePortionGrams = schedulePortionGrams,
    scheduleFoodType = scheduleFoodType,
)
