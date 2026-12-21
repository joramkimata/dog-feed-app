package com.example.dogfeed.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.dogfeed.data.local.dao.LogDao
import com.example.dogfeed.data.local.dao.PetDao
import com.example.dogfeed.data.local.dao.ScheduleDao
import com.example.dogfeed.data.local.entity.FeedingLog
import com.example.dogfeed.data.local.entity.FeedingSchedule
import com.example.dogfeed.data.local.entity.Pet

@Database(
    entities = [Pet::class, FeedingSchedule::class, FeedingLog::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(DogFeedConverters::class)
abstract class DogFeedDatabase : RoomDatabase() {
    abstract fun petDao(): PetDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun logDao(): LogDao

    companion object {
        const val NAME = "dogfeed.db"
        const val VERSION = 1
    }
}
