package tz.co.izwebgroup.dogfeed.data.local

import androidx.room.Room
import tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule
import tz.co.izwebgroup.dogfeed.data.local.entity.FoodType
import tz.co.izwebgroup.dogfeed.data.local.entity.Pet
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalTime

/**
 * T3.2 added the nullable "notes" column to feeding_schedules (v1 -> v2).
 * This proves the v2 schema round-trips it; the migration itself is the
 * additive `ALTER TABLE ... ADD COLUMN notes TEXT` in DogFeedDatabase.
 */
@RunWith(RobolectricTestRunner::class)
class ScheduleNotesColumnTest {

    @Test
    fun `schedule notes survive insert, read and update`() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            DogFeedDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        try {
            val petId = database.petDao().insert(Pet(name = "Bella", photoUri = null, notes = null))
            val scheduleId = database.scheduleDao().insert(
                FeedingSchedule(
                    petId = petId,
                    timeOfDay = LocalTime.of(18, 30),
                    repeatDays = 0b0111110, // Mon-Fri
                    portionGrams = 180,
                    foodType = FoodType.DRY,
                    notes = "Soak kibble in warm water",
                ),
            )

            val loaded = database.scheduleDao().getById(scheduleId)
            assertEquals("Soak kibble in warm water", loaded?.notes)

            database.scheduleDao().update(checkNotNull(loaded).copy(notes = null))
            assertNull(database.scheduleDao().getById(scheduleId)?.notes)
        } finally {
            database.close()
        }
    }
}
