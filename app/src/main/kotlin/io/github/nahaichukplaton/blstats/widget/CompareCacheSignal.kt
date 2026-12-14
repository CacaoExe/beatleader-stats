package io.github.nahaichukplaton.blstats.widget

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.core.data.widget.ComparisonCacheListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Сигнал «кэш сравнения изменился»: приложение досчитало пару, и виджет должен перечитать счёт побед и скоры, не
 * дожидаясь фоновой проверки. [changes] растёт при каждом сигнале; поток моделей виджета следит за ним (см.
 * [CompareWidgetData.observe]).
 */
@Singleton
class CompareCacheSignal @Inject constructor() : ComparisonCacheListener {
    private val counter = MutableStateFlow(0)

    val changes: StateFlow<Int> = counter

    override suspend fun onComparisonCached(playerAId: String, playerBId: String) {
        counter.update { it + 1 }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CompareCacheModule {
    @Binds
    abstract fun bindComparisonCacheListener(signal: CompareCacheSignal): ComparisonCacheListener
}
