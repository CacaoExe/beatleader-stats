package io.github.nahaichukplaton.blstats.core.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.core.data.repository.AndroidDataLog
import io.github.nahaichukplaton.blstats.core.data.repository.DataLog

/** Лог сбоев хранилища для репозиториев; в тестах подменяется записывающей реализацией. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class LogModule {
    @Binds
    abstract fun bindDataLog(log: AndroidDataLog): DataLog
}
