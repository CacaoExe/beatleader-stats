package io.github.nahaichukplaton.blstats.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

/** Часы для проверки свежести кэша; в тестах подменяются. */
@Module
@InstallIn(SingletonComponent::class)
internal object ClockModule {
    @Provides
    fun provideClock(): Clock = Clock.systemUTC()
}
