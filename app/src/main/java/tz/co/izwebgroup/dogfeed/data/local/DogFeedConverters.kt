package tz.co.izwebgroup.dogfeed.data.local

import androidx.room.TypeConverter
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import java.time.LocalTime

/**
 * Room type conversions.
 *
 * LocalTime is stored as seconds since midnight: compact, timezone-free, and
 * directly comparable in SQL against "current second of day" for the
 * day-of-week-aware next-feed query.
 */
class DogFeedConverters {
    @TypeConverter
    fun localTimeToSeconds(time: LocalTime): Int = time.toSecondOfDay()

    @TypeConverter
    fun secondsToLocalTime(seconds: Int): LocalTime = LocalTime.ofSecondOfDay(seconds.toLong())

    @TypeConverter
    fun feedingStatusToName(status: FeedingStatus): String = status.name

    @TypeConverter
    fun nameToFeedingStatus(name: String): FeedingStatus = FeedingStatus.valueOf(name)

    @TypeConverter
    fun foodTypeToName(type: FoodType): String = type.name

    @TypeConverter
    fun nameToFoodType(name: String): FoodType = FoodType.valueOf(name)
}
