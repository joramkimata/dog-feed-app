package tz.co.izwebgroup.dogfeed

import android.app.AlarmManager
import android.content.pm.PackageManager
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tz.co.izwebgroup.dogfeed.data.local.DogFeedDatabase
import javax.inject.Inject

/**
 * TASK-19 infrastructure smoke test: proves the Hilt instrumentation setup
 * (HiltTestRunner + HiltAndroidRule) injects the app's real graph on-device.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class HiltSmokeTest {

    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var database: DogFeedDatabase

    @Before
    fun setUp() {
        hiltRule.inject()
    }

    @Test
    fun hiltGraphProvidesTheAppDatabase() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        Log.i("T19SMOKE", "application=${app.javaClass.name}")
        Log.i("T19SMOKE", "petCount=${database.petDao().count()}")
        check(database.petDao().count() >= 0)
    }

    @Test
    fun reminderPermissionsSatisfyTheOnboardingGate() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val notifications = context.checkSelfPermission(
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        val exactAlarms = alarmManager.canScheduleExactAlarms()
        Log.i("T19SMOKE", "notifications=$notifications exactAlarms=$exactAlarms")
        check(notifications && exactAlarms) {
            "Onboarding gate would block: notifications=$notifications exactAlarms=$exactAlarms"
        }
    }
}
