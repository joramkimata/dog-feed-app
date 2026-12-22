package tz.co.izwebgroup.dogfeed.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingStatus
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import java.io.File
import java.time.LocalTime

/**
 * TASK-19: the full v1 → v2 → v3 upgrade chain on a **real file database on
 * a device**, opened by the real Room upgrade pipeline.
 *
 * Unlike the Robolectric [ScheduleCreatedAtMigrationTest] (which drives one
 * migration step through a hand-rolled helper), this test builds a genuine v1
 * install artifact — the exact DDL and indices exported in
 * `app/schemas/.../1.json`, plus the `room_master_table` row a real v1 app
 * wrote (identity hash `d9ff539909c81b9e8766681aa38e0b20`, version stored via
 * `PRAGMA user_version`) — seeds legacy rows, and then opens the file with
 * the production `Room.databaseBuilder` configuration (both production
 * migrations registered). That exercises Room's own `onUpgrade`:
 * migration-path finding, `MIGRATION_1_2`, `MIGRATION_2_3`, post-migration
 * schema validation ("Migration didn't properly handle…") and identity
 * update — none of which a hand-rolled helper proves.
 */
@RunWith(AndroidJUnit4::class)
class DogFeedMigrationInstrumentedTest {

    private val dbName = "t19-v1-migration.db"
    private lateinit var context: Context
    private lateinit var dbFile: File

    // Verbatim from app/schemas/.../1.json (placeholders substituted).
    private val v1PetsDdl =
        "CREATE TABLE IF NOT EXISTS `pets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`name` TEXT NOT NULL, `photoUri` TEXT, `notes` TEXT)"

    private val v1FeedingSchedulesDdl =
        "CREATE TABLE IF NOT EXISTS `feeding_schedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`petId` INTEGER NOT NULL, `timeOfDay` INTEGER NOT NULL, `repeatDays` INTEGER NOT NULL, " +
            "`portionGrams` INTEGER NOT NULL, `foodType` TEXT NOT NULL, `enabled` INTEGER NOT NULL, " +
            "FOREIGN KEY(`petId`) REFERENCES `pets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"

    private val v1FeedingLogsDdl =
        "CREATE TABLE IF NOT EXISTS `feeding_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`scheduleId` INTEGER, `petId` INTEGER NOT NULL, `plannedAt` INTEGER NOT NULL, " +
            "`actualAt` INTEGER, `status` TEXT NOT NULL, `note` TEXT, " +
            "FOREIGN KEY(`petId`) REFERENCES `pets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
            "FOREIGN KEY(`scheduleId`) REFERENCES `feeding_schedules`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )"

    private val v1IndexDdl = listOf(
        "CREATE INDEX IF NOT EXISTS `index_feeding_schedules_petId` ON `feeding_schedules` (`petId`)",
        "CREATE INDEX IF NOT EXISTS `index_feeding_logs_petId` ON `feeding_logs` (`petId`)",
        "CREATE INDEX IF NOT EXISTS `index_feeding_logs_plannedAt` ON `feeding_logs` (`plannedAt`)",
        "CREATE INDEX IF NOT EXISTS `index_feeding_logs_scheduleId` ON `feeding_logs` (`scheduleId`)",
        "CREATE INDEX IF NOT EXISTS `index_feeding_logs_petId_plannedAt` ON `feeding_logs` (`petId`, `plannedAt`)",
    )

    // Verbatim setupQueries from 1.json — what a real v1 install wrote.
    private val v1MasterTableDdl =
        "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)"
    private val v1IdentityHash = "d9ff539909c81b9e8766681aa38e0b20"

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        dbFile = context.getDatabasePath(dbName)
        deleteDatabaseFiles()
    }

    @After
    fun tearDown() {
        deleteDatabaseFiles()
    }

    private fun deleteDatabaseFiles() {
        listOf(dbFile, File("${dbFile.path}-wal"), File("${dbFile.path}-shm"), File("${dbFile.path}-journal"))
            .forEach { it.delete() }
    }

    /** Creates the exact artifact a v1 install would have left behind. */
    private fun createV1Database() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(v1PetsDdl)
                        db.execSQL(v1FeedingSchedulesDdl)
                        db.execSQL(v1FeedingLogsDdl)
                        v1IndexDdl.forEach { db.execSQL(it) }
                        db.execSQL(v1MasterTableDdl)
                        db.execSQL(
                            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '$v1IdentityHash')",
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase.use { db ->
            db.execSQL("INSERT INTO pets (id, name, photoUri, notes) VALUES (1, 'Bella', NULL, NULL)")
            db.execSQL("INSERT INTO pets (id, name, photoUri, notes) VALUES (2, 'Max', NULL, 'veteran')")
            // 07:30 daily breakfast (27000 s = 7*3600 + 30*60); legacy rows predate `notes`.
            db.execSQL(
                "INSERT INTO feeding_schedules (id, petId, timeOfDay, repeatDays, portionGrams, foodType, enabled) " +
                    "VALUES (1, 1, 27000, 127, 180, 'DRY', 1)",
            )
            db.execSQL(
                "INSERT INTO feeding_schedules (id, petId, timeOfDay, repeatDays, portionGrams, foodType, enabled) " +
                    "VALUES (2, 2, 65400, 127, 220, 'WET', 1)",
            )
            db.execSQL(
                "INSERT INTO feeding_logs (id, scheduleId, petId, plannedAt, actualAt, status, note) " +
                    "VALUES (1, 1, 1, 1700000000000, 1700000060000, 'FED', NULL)",
            )
            db.execSQL(
                "INSERT INTO feeding_logs (id, scheduleId, petId, plannedAt, actualAt, status, note) " +
                    "VALUES (2, NULL, 2, 1700086400000, NULL, 'MISSED', NULL)",
            )
        }
        helper.close()
    }

    /** The production open path: same builder configuration as DatabaseModule. */
    private fun openRoomV3(): DogFeedDatabase =
        Room
            .databaseBuilder(context, DogFeedDatabase::class.java, dbName)
            .addMigrations(DogFeedDatabase.MIGRATION_1_2, DogFeedDatabase.MIGRATION_2_3)
            .build()

    @Test
    fun realV1DatabaseUpgradesInPlaceThroughRoomAndKeepsItsData() = runBlocking {
        createV1Database()

        // Sanity: the file really is a v1 artifact before the upgrade.
        val before = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        before.writableDatabase.use { db ->
            assertEquals(1, db.version)
            db.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(v1IdentityHash, cursor.getString(0))
            }
            db.query("PRAGMA table_info(feeding_schedules)").use { cursor ->
                val columns = buildList { while (cursor.moveToNext()) add(cursor.getString(1)) }
                assertTrue("v1 must not have notes yet", "notes" !in columns)
                assertTrue("v1 must not have createdAt yet", "createdAt" !in columns)
            }
        }
        before.close()

        // The real upgrade: Room sees user_version 1 vs 3, runs MIGRATION_1_2
        // then MIGRATION_2_3, validates the result against the v3 schema and
        // rewrites the identity hash. Any mismatch throws here.
        val db = openRoomV3()
        try {
            val sqlite = db.openHelper.writableDatabase
            assertEquals(3, sqlite.version)

            // Legacy data survived both ALTERs, with the v2/v3 columns backfilled.
            sqlite.query(
                "SELECT petId, timeOfDay, repeatDays, portionGrams, foodType, enabled, notes, createdAt " +
                    "FROM feeding_schedules WHERE id = 1",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals(27000, cursor.getInt(1))
                assertEquals(127, cursor.getInt(2))
                assertEquals(180, cursor.getInt(3))
                assertEquals("DRY", cursor.getString(4))
                assertEquals(1, cursor.getInt(5))
                assertNull("MIGRATION_1_2 backfills notes as NULL", cursor.getString(6))
                assertEquals("MIGRATION_2_3 backfills the guard-exempt sentinel", 0L, cursor.getLong(7))
            }
            sqlite.query(
                "SELECT COUNT(*) FROM feeding_logs WHERE status IN ('FED','MISSED')",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }

            // Room can read the migrated rows through the real DAOs and converters.
            val pets = db.petDao().observeAll().first()
            assertEquals(listOf("Bella", "Max"), pets.map { it.name })

            val breakfast = db.scheduleDao().getById(1)!!
            assertEquals(LocalTime.of(7, 30), breakfast.timeOfDay)
            assertEquals(FoodType.DRY, breakfast.foodType)
            assertNull(breakfast.notes)
            assertEquals(0L, breakfast.createdAt)

            val converted = db.logDao().getLogsSince(0, null)
            assertEquals(2, converted.size)
            assertEquals(FeedingStatus.FED, converted[0].status)
            assertEquals(1L, converted[0].scheduleId)
            assertEquals(FeedingStatus.MISSED, converted[1].status)
            assertNull(converted[1].scheduleId)

            // The migrated table shape matches a fresh v3 Room database exactly
            // (columns, types, nullability, pk position; defaults excluded).
            val migrated = tableShape(sqlite, "feeding_schedules")
            val fresh = Room.inMemoryDatabaseBuilder(context, DogFeedDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                assertEquals(
                    tableShape(fresh.openHelper.writableDatabase, "feeding_schedules"),
                    migrated,
                )
            } finally {
                fresh.close()
            }

            // Writes work through the migrated schema.
            val newScheduleId = db.scheduleDao().insert(
                FeedingSchedule(
                    petId = 1,
                    timeOfDay = LocalTime.of(19, 0),
                    repeatDays = 127,
                    portionGrams = 150,
                    foodType = FoodType.RAW,
                    notes = "post-migration insert",
                    createdAt = 1_700_000_000_000,
                ),
            )
            val stored = db.scheduleDao().getById(newScheduleId)!!
            assertEquals("post-migration insert", stored.notes)
            assertEquals(1_700_000_000_000L, stored.createdAt)
        } finally {
            db.close()
        }

        // A second open must not re-run migrations or trip the identity check:
        // the file now carries the v3 identity hash and version 3.
        val reopened = openRoomV3()
        try {
            assertEquals(3, reopened.openHelper.writableDatabase.version)
            assertEquals(3, reopened.scheduleDao().observeAll().first().size)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun migratedFileShapeMatchesFreshV3ForEveryTable() {
        createV1Database()
        val db = openRoomV3()
        try {
            val fresh = Room.inMemoryDatabaseBuilder(context, DogFeedDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                for (table in listOf("pets", "feeding_schedules", "feeding_logs")) {
                    assertEquals(
                        "table $table must match the fresh v3 schema after upgrade",
                        tableShape(fresh.openHelper.writableDatabase, table),
                        tableShape(db.openHelper.writableDatabase, table),
                    )
                }
                val migratedIndexes = indexNames(db.openHelper.writableDatabase)
                val freshIndexes = indexNames(fresh.openHelper.writableDatabase)
                assertEquals(
                    "all five v1 indices must survive both migrations",
                    freshIndexes,
                    migratedIndexes,
                )
            } finally {
                fresh.close()
            }
        } finally {
            db.close()
        }
    }

    /** (cid, name, type, notnull, pk) per row — defaults excluded on purpose. */
    private fun tableShape(db: SupportSQLiteDatabase, table: String): List<String> =
        db.query("PRAGMA table_info($table)").use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        "${cursor.getInt(0)}|${cursor.getString(1)}|${cursor.getString(2)}" +
                            "|${cursor.getInt(3)}|${cursor.getInt(5)}",
                    )
                }
            }
        }

    private fun indexNames(db: SupportSQLiteDatabase): List<String> =
        db.query("SELECT name FROM sqlite_master WHERE type = 'index' AND sql IS NOT NULL ORDER BY name").use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }
}
