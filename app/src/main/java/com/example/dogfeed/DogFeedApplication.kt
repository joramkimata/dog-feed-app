package com.example.dogfeed

import android.app.Application
import com.example.dogfeed.data.notifications.FeedingNotifier
import com.example.dogfeed.data.seed.SeedDataSource
import com.example.dogfeed.domain.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class DogFeedApplication : Application() {

    @Inject
    lateinit var seedDataSource: SeedDataSource

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    @Inject
    lateinit var feedingNotifier: FeedingNotifier

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        feedingNotifier.ensureChannel()
        appScope.launch {
            // Demo data for fresh debug installs only; release builds never seed.
            seedDataSource.seedIfEmpty()
            // Reconcile on every start: the OS drops armed alarms on reboot,
            // app update, and force-stop, and seeded schedules bypassed the
            // use cases that would have armed them.
            reminderScheduler.rescheduleAll()
        }
    }
}
