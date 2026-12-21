package com.example.dogfeed.di

import com.example.dogfeed.data.repository.DefaultLogRepository
import com.example.dogfeed.data.repository.DefaultPetRepository
import com.example.dogfeed.data.repository.DefaultScheduleRepository
import com.example.dogfeed.data.repository.LogRepository
import com.example.dogfeed.data.repository.PetRepository
import com.example.dogfeed.data.repository.ScheduleRepository
import com.example.dogfeed.domain.NoOpReminderScheduler
import com.example.dogfeed.domain.ReminderScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Repository and use-case bindings (T1.2). Use cases have @Inject constructors
 * and need no bindings. The ReminderScheduler binding is the T1.2 seam: T2.2
 * replaces it with the real exact-alarm scheduler (in SchedulerModule).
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

    @Binds
    abstract fun bindReminderScheduler(impl: NoOpReminderScheduler): ReminderScheduler
}
