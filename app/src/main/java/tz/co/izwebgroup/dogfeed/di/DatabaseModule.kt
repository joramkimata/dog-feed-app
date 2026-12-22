package tz.co.izwebgroup.dogfeed.di

import android.content.Context
import androidx.room.Room
import tz.co.izwebgroup.dogfeed.data.local.DogFeedDatabase
import tz.co.izwebgroup.dogfeed.data.local.dao.LogDao
import tz.co.izwebgroup.dogfeed.data.local.dao.PetDao
import tz.co.izwebgroup.dogfeed.data.local.dao.ScheduleDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Room database and DAO providers (T1.1). Repositories building on these DAOs
 * land in T1.2 via [RepositoryModule].
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): DogFeedDatabase =
        Room.databaseBuilder(context, DogFeedDatabase::class.java, DogFeedDatabase.NAME)
            .addMigrations(DogFeedDatabase.MIGRATION_1_2, DogFeedDatabase.MIGRATION_2_3)
            .build()

    @Provides
    fun providePetDao(database: DogFeedDatabase): PetDao = database.petDao()

    @Provides
    fun provideScheduleDao(database: DogFeedDatabase): ScheduleDao = database.scheduleDao()

    @Provides
    fun provideLogDao(database: DogFeedDatabase): LogDao = database.logDao()
}
