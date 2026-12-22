package tz.co.izwebgroup.dogfeed.data.local

import androidx.room.Room
import tz.co.izwebgroup.dogfeed.data.local.dao.LogDao
import tz.co.izwebgroup.dogfeed.data.local.dao.PetDao
import tz.co.izwebgroup.dogfeed.data.local.dao.ScheduleDao
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Shared setup for DAO tests: an in-memory [DogFeedDatabase] on Robolectric
 * (plain JVM, no device). The suite runs with TZ=UTC (set on the test task)
 * so SQL `strftime(..., 'localtime')` and java.time agree deterministically.
 */
@RunWith(RobolectricTestRunner::class)
abstract class BaseDaoTest {
    protected lateinit var database: DogFeedDatabase
    protected lateinit var petDao: PetDao
    protected lateinit var scheduleDao: ScheduleDao
    protected lateinit var logDao: LogDao

    @Before
    fun setUpDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            DogFeedDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        petDao = database.petDao()
        scheduleDao = database.scheduleDao()
        logDao = database.logDao()
    }

    @After
    fun tearDownDatabase() {
        database.close()
    }
}
