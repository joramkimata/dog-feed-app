package tz.co.izwebgroup.dogfeed.di

import tz.co.izwebgroup.dogfeed.data.repository.DefaultLogRepository
import tz.co.izwebgroup.dogfeed.data.repository.DefaultPetRepository
import tz.co.izwebgroup.dogfeed.data.repository.DefaultScheduleRepository
import tz.co.izwebgroup.dogfeed.data.repository.LogRepository
import tz.co.izwebgroup.dogfeed.data.repository.PetRepository
import tz.co.izwebgroup.dogfeed.data.repository.ScheduleRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Repository and use-case bindings (T1.2). Use cases have @Inject constructors
 * and need no bindings. The ReminderScheduler seam moved to SchedulerModule
 * (T2.2), where the real exact-alarm implementation is bound.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    abstract fun bindPetRepository(impl: DefaultPetRepository): PetRepository

    @Binds
    abstract fun bindScheduleRepository(impl: DefaultScheduleRepository): ScheduleRepository

    @Binds
    abstract fun bindLogRepository(impl: DefaultLogRepository): LogRepository
}
