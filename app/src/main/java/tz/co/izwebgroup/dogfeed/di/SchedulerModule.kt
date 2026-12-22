package tz.co.izwebgroup.dogfeed.di

import tz.co.izwebgroup.dogfeed.data.reminder.AndroidReminderScheduler
import tz.co.izwebgroup.dogfeed.domain.ReminderScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Alarm scheduling bindings (T2.2): the T1.2 seam bound to the real
 * exact-alarm scheduler. A missed-feed reconcile worker lands here with T2.4.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SchedulerModule {
    @Binds
    abstract fun bindReminderScheduler(impl: AndroidReminderScheduler): ReminderScheduler
}
