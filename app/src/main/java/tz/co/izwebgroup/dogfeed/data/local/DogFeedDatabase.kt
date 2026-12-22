package tz.co.izwebgroup.dogfeed.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import tz.co.izwebgroup.dogfeed.data.local.dao.LogDao
import tz.co.izwebgroup.dogfeed.data.local.dao.PetDao
import tz.co.izwebgroup.dogfeed.data.local.dao.ScheduleDao
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingLog
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet

@Database(
    entities = [Pet::class, FeedingSchedule::class, FeedingLog::class],
    version = 3,
    exportSchema = true,
)
@TypeConverters(DogFeedConverters::class)
abstract class DogFeedDatabase : RoomDatabase() {
    abstract fun petDao(): PetDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun logDao(): LogDao

    companion object {
        const val NAME = "dogfeed.db"
        const val VERSION = 3

        /** v1 → v2 (T3.2): nullable "notes" column on feeding_schedules for the editor. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE feeding_schedules ADD COLUMN notes TEXT")
            }
        }

        /**
         * v2 → v3 (TASK-14): "createdAt" (epoch millis) on feeding_schedules so
         * the MISSED reconcile pass can skip occurrences that predate the
         * schedule. The DEFAULT 0 is deliberate: 0 is the guard-exempt
         * "predates this column" sentinel (see [FeedingSchedule.createdAt]), so
         * every pre-existing schedule keeps the full 7-day lookback exactly as
         * before the fix — and the migration stays deterministic (no wall clock
         * baked into the stored value, nothing tied to the reconcile window size).
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE feeding_schedules " +
                        "ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0",
                )
            }
        }
    }
}
