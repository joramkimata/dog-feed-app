package com.example.dogfeed.di

import com.example.dogfeed.data.settings.DataStoreQuietHoursStore
import com.example.dogfeed.domain.QuietHoursStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Settings-screen bindings (T3.5): quiet-hours persistence. */
@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {
    @Binds
    abstract fun bindQuietHoursStore(impl: DataStoreQuietHoursStore): QuietHoursStore
}
