package com.example.dogfeed.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Room database and DAO providers. Empty until T1.1 lands the schema
 * (Pet, FeedingSchedule, FeedingLog).
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule
