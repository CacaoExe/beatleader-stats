package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.model.CapturedMap
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.network.beatleader.ClanDataSource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Кланы: рейтинг, страница клана, его участники и захваченные карты.
 *
 * Не кэшируется в Room: рейтинг кланов и списки карт большие, часто меняются и только читаются,
 * поэтому, как и мировой рейтинг игроков, идут напрямую из сети. Ошибка страницы приходит в UI
 * как `LoadState.Error` с [DataErrorException] внутри.
 */
interface ClanRepository {
    /** Рейтинг кланов по порядку сервера, страницами. */
    fun observeClans(): Flow<PagingData<ClanSummary>>

    /** Клан по тегу. `NotFound`, если такого нет. */
    suspend fun getClan(tag: String): DataResult<ClanDetails>

    /** Участники клана страницами. В [Player] заполнены ник, аватар, страна, PP и ранги. */
    fun observeMembers(tag: String): Flow<PagingData<Player>>

    /** Карты, захваченные кланом, страницами. */
    fun observeCapturedMaps(tag: String): Flow<PagingData<CapturedMap>>
}

internal class NetworkClanRepository @Inject constructor(
    private val network: ClanDataSource,
) : ClanRepository {
    override fun observeClans(): Flow<PagingData<ClanSummary>> =
        networkPager(PAGE_SIZE, key = { it.id }) { page, count -> network.getClans(page, count) }

    override suspend fun getClan(tag: String): DataResult<ClanDetails> = network.getClan(tag)

    override fun observeMembers(tag: String): Flow<PagingData<Player>> =
        networkPager(PAGE_SIZE, key = { it.id }) { page, count -> network.getClanMembers(tag, page, count) }

    override fun observeCapturedMaps(tag: String): Flow<PagingData<CapturedMap>> =
        networkPager(PAGE_SIZE, key = { it.leaderboardId }) { page, count -> network.getClanMaps(tag, page, count) }

    private companion object {
        const val PAGE_SIZE = 30
    }
}
