package com.example.dogfeed.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Alarm/WorkManager scheduling bindings. Empty until T2.2 (DST-safe alarm
 * scheduler, BOOT_COMPLETED rescheduling, missed-feed reconcile worker).
 */
@Module
@InstallIn(SingletonComponent::class)
object SchedulerModule
