package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Qualifier

/** Dispatcher для расчёта раскладки карты захватов; в тестах подменяется. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class LayoutDispatcher

@Module
@InstallIn(SingletonComponent::class)
internal object LayoutDispatcherModule {
    @Provides
    @LayoutDispatcher
    fun provideLayoutDispatcher(): CoroutineDispatcher = Dispatchers.Default
}
