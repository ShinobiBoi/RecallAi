package com.besha.recallai.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

@Module
@InstallIn(SingletonComponent::class)
internal object ClockModule {

    /** Unscoped, so a time-zone change is picked up by the next injection. Tests pass a fixed clock. */
    @Provides
    fun provideClock(): Clock = Clock.systemDefaultZone()
}
