package com.example.dogfeed

import android.app.Application
import com.example.dogfeed.data.seed.SeedDataSource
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

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Demo data for fresh debug installs only; release builds never seed.
        if (BuildConfig.DEBUG) {
            appScope.launch { seedDataSource.seedIfEmpty() }
        }
    }
}
