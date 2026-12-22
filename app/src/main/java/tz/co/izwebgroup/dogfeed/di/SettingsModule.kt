package tz.co.izwebgroup.dogfeed.di

import tz.co.izwebgroup.dogfeed.data.settings.DataStoreQuietHoursStore
import tz.co.izwebgroup.dogfeed.domain.QuietHoursStore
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
