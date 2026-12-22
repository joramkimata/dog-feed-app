package tz.co.izwebgroup.dogfeed.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * TASK-14: v2 → v3 adds `feeding_schedules.createdAt INTEGER NOT NULL
 * DEFAULT 0`. The 0 backfill is the guard-exempt "predates this column"
 * sentinel (see [tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule.createdAt]),
 * so every migrated schedule keeps the full 7-day MISSED lookback exactly as
 * before the fix — the domain-level proof of that lives in
 * ReconcileMissedFeedingsTest (createdAt = 0 schedules mark the whole window).
 *
 * This test builds a v2-shaped database from the DDL exported in
 * `app/schemas/.../2.json` (frozen — v2 can never change), applies
 * [DogFeedDatabase.MIGRATION_2_3] the way Room does during an upgrade, and
 * checks both the data backfill and the resulting table shape against a
 * fresh v3 in-memory Room database. The full chain — a real v2 install
 * upgrading in place — is proven on the device (see the PR description);
 * the `DEFAULT 0` clause differs from Room's generated DDL by design
 * (Room applies Kotlin defaults in code), so the shape comparison ignores
 * the default value and compares columns, types, nullability and keys.
 */
@RunWith(RobolectricTestRunner::class)
class ScheduleCreatedAtMigrationTest {

    private val dbName = "migration-t14-test.db"

    // Verbatim from app/schemas/tz.co.izwebgroup.dogfeed.data.local.DogFeedDatabase/2.json.
    private val v2PetsDdl =
        "CREATE TABLE IF NOT EXISTS `pets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`name` TEXT NOT NULL, `photoUri` TEXT, `notes` TEXT)"

    private val v2FeedingSchedulesDdl =
        "CREATE TABLE IF NOT EXISTS `feeding_schedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`petId` INTEGER NOT NULL, `timeOfDay` INTEGER NOT NULL, `repeatDays` INTEGER NOT NULL, " +
            "`portionGrams` INTEGER NOT NULL, `foodType` TEXT NOT NULL, `enabled` INTEGER NOT NULL, " +
            "`notes` TEXT, FOREIGN KEY(`petId`) REFERENCES `pets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"

    private val v2IndexDdl =
        "CREATE INDEX IF NOT EXISTS `index_feeding_schedules_petId` " +
            "ON `feeding_schedules` (`petId`)"

    private fun openHelper(context: Context, version: Int) =
        FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit

                    override fun onUpgrade(
                        db: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int,
                    ) {
                        // Exactly what Room's MigrationContainer does per step.
                        when (oldVersion) {
                            2 -> DogFeedDatabase.MIGRATION_2_3.migrate(db)
                        }
                    }
                })
                .build(),
        )

    @Test
    fun `migration backfills createdAt 0 and matches the v3 schema`() {
        val context = RuntimeEnvironment.getApplication()

        // 1) Build the v2 database and seed one legacy schedule.
        val v2 = openHelper(context, 2)
        v2.writableDatabase.use { db ->
            db.execSQL(v2PetsDdl)
            db.execSQL(v2FeedingSchedulesDdl)
            db.execSQL(v2IndexDdl)
            db.execSQL("INSERT INTO pets (id, name, photoUri, notes) VALUES (1, 'Bella', NULL, NULL)")
            db.execSQL(
                "INSERT INTO feeding_schedules " +
                    "(id, petId, timeOfDay, repeatDays, portionGrams, foodType, enabled, notes) " +
                    "VALUES (1, 1, 27000, 127, 180, 'DRY', 1, 'soak it')",
            )
        }
        v2.close()

        // 2) Upgrade to v3 through the real migration.
        val v3 = openHelper(context, 3)
        v3.writableDatabase.use { db ->
            // 3) The legacy row survives untouched, with createdAt backfilled to 0.
            db.query(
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
                assertEquals("soak it", cursor.getString(6))
                assertEquals("legacy rows must get the guard-exempt sentinel", 0L, cursor.getLong(7))
            }

            // A raw insert that omits the column still satisfies NOT NULL via DEFAULT 0.
            db.execSQL(
                "INSERT INTO feeding_schedules (id, petId, timeOfDay, repeatDays, portionGrams, foodType, enabled) " +
                    "VALUES (2, 1, 65400, 127, 190, 'DRY', 1)",
            )
            db.query("SELECT createdAt FROM feeding_schedules WHERE id = 2").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0L, cursor.getLong(0))
            }

            // 4) The migrated table shape matches Room's generated v3 schema.
            val migratedShape = tableInfo(db, "feeding_schedules")
            val generated = Room.inMemoryDatabaseBuilder(
                context,
                DogFeedDatabase::class.java,
            ).allowMainThreadQueries().build()
            try {
                val generatedShape = tableInfo(generated.openHelper.writableDatabase, "feeding_schedules")
                assertEquals(generatedShape, migratedShape)
            } finally {
                generated.close()
            }
        }
        v3.close()
        context.deleteDatabase(dbName)
    }

    /** (cid, name, type, notnull, pk) per row — default values excluded on purpose. */
    private fun tableInfo(db: androidx.sqlite.db.SupportSQLiteDatabase, table: String): List<String> =
        db.query("PRAGMA table_info($table)").use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add("${cursor.getInt(0)}|${cursor.getString(1)}|${cursor.getString(2)}|${cursor.getInt(3)}|${cursor.getInt(5)}")
                }
            }
        }
}
