package io.github.nahaichukplaton.blstats.feature.profile

import io.github.nahaichukplaton.blstats.core.data.repository.PlayerAwardsRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.PlayerAwards
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Значки и достижения в памяти; как и настоящий репозиторий, хранит их под ID, с которым их запросили. */
internal class FakePlayerAwardsRepository : PlayerAwardsRepository {
    private val cache = MutableStateFlow<Map<String, PlayerAwards>>(emptyMap())
    val observedIds = mutableListOf<String>()
    val refreshedIds = mutableListOf<String>()

    /** Что «придёт из сети» при следующем обновлении; `null` — кэш не меняется. */
    var remote: PlayerAwards? = null
    var error: DataError? = null

    /** Если `true`, обновление зависает навсегда (сеть без ответа) и завершается только отменой. */
    var hangs = false
    var cancelledRefreshes = 0

    fun setCached(playerId: String, awards: PlayerAwards) {
        cache.value = cache.value + (playerId to awards)
    }

    override fun observeAwards(playerId: String): Flow<PlayerAwards> {
        observedIds += playerId
        return cache.map { it[playerId] ?: PlayerAwards() }
    }

    override suspend fun refreshAwards(playerId: String): DataResult<Unit> {
        refreshedIds += playerId
        if (hangs) {
            try {
                awaitCancellation()
            } catch (e: CancellationException) {
                cancelledRefreshes++
                throw e
            }
        }
        error?.let { return DataResult.Failure(it) }
        remote?.let { setCached(playerId, it) }
        return DataResult.Success(Unit)
    }
}
