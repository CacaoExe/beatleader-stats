package io.github.nahaichukplaton.blstats.feature.clans

import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.model.CapturedMap
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Player
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

private val Idle = LoadState.NotLoading(endOfPaginationReached = true)

/** [ClanRepository] в памяти: каждый список отдаётся одной страницей. */
class FakeClanRepository(
    private val clans: List<ClanSummary> = emptyList(),
    private val details: List<ClanDetails> = emptyList(),
    private val members: List<Player> = emptyList(),
    private val maps: List<CapturedMap> = emptyList(),
) : ClanRepository {
    /** Пока задана, [getClan] завершается этой ошибкой. */
    var error: DataError? = null

    /** Теги при каждом вызове [getClan]. */
    val clanRequests = mutableListOf<String>()

    /** Теги при каждом вызове [observeMembers]. */
    val memberRequests = mutableListOf<String>()

    /** Теги при каждом вызове [observeCapturedMaps]. */
    val mapRequests = mutableListOf<String>()

    /** Сколько раз открыт поток рейтинга. */
    var rankingRequests = 0
        private set

    // Состояния загрузки заданы явно: без них `asSnapshot` ждёт завершения загрузки и не возвращается.
    private fun <T : Any> pageOf(items: List<T>): PagingData<T> =
        PagingData.from(items, sourceLoadStates = LoadStates(Idle, Idle, Idle))

    override fun observeClans(): Flow<PagingData<ClanSummary>> {
        rankingRequests++
        return flowOf(pageOf(clans))
    }

    override suspend fun getClan(tag: String): DataResult<ClanDetails> {
        clanRequests += tag
        error?.let { return DataResult.Failure(it) }
        val found = details.firstOrNull { it.summary.tag == tag }
        return if (found != null) DataResult.Success(found) else DataResult.Failure(DataError.NotFound)
    }

    override fun observeMembers(tag: String): Flow<PagingData<Player>> {
        memberRequests += tag
        return flowOf(pageOf(members))
    }

    override fun observeCapturedMaps(tag: String): Flow<PagingData<CapturedMap>> {
        mapRequests += tag
        return flowOf(pageOf(maps))
    }
}
