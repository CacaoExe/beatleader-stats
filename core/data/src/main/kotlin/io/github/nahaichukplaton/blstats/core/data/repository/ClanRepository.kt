package io.github.nahaichukplaton.blstats.core.data.repository

import android.database.SQLException
import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.data.di.IoDispatcher
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.getOrNull
import io.github.nahaichukplaton.blstats.core.network.beatleader.ClanDataSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/**
 * Кланы: рейтинг, страница клана, его участники, карты и история, карта захватов.
 *
 * Не кэшируется в Room: рейтинг кланов и списки карт большие, часто меняются и только читаются,
 * поэтому, как и мировой рейтинг игроков, идут напрямую из сети. Ошибка страницы приходит в UI
 * как `LoadState.Error` с [DataErrorException] внутри.
 */
interface ClanRepository {
    /**
     * Рейтинг кланов страницами, от лучших к худшим по [sort]. [search] ищет по тегу и названию,
     * пустая строка — весь список. Место в выбранной сортировке — это номер строки, а не [ClanSummary.rank].
     */
    fun observeClans(sort: ClanSort = ClanSort.Captured, search: String = ""): Flow<PagingData<ClanSummary>>

    /**
     * Кланы закреплённого профиля в его порядке. Поток отдаёт новый список, когда меняется профиль или его кланы.
     * При смене профиля прежние кланы сразу сменяются пустым списком, а до первой загрузки поток ничего не отдаёт.
     * Нет профиля, кланов или сети — пустой список. Клан, который не загрузился, пропускается; чтобы повторить
     * загрузку, поток собирают заново.
     */
    fun observeMyClans(): Flow<List<ClanSummary>>

    /** Клан по тегу. `NotFound`, если такого нет. */
    suspend fun getClan(tag: String): DataResult<ClanDetails>

    /**
     * До [count] последних точек истории, от старых к новым. Нужен [ClanSummary.id], а не тег.
     * Истории нет — успех с пустым списком.
     */
    suspend fun getHistory(clanId: Int, count: Int = DEFAULT_HISTORY_COUNT): DataResult<List<ClanHistoryPoint>>

    /** Участники клана страницами. В [Player] заполнены ник, аватар, страна, PP и ранги. */
    fun observeMembers(tag: String, sort: ClanMemberSort = ClanMemberSort.Pp): Flow<PagingData<Player>>

    /** Карты, где у клана есть скоры, страницами. От [sort] зависят и состав списка, и смысл [ClanMap.pp]. */
    fun observeMaps(tag: String, sort: ClanMapSort = ClanMapSort.CapturedFirst): Flow<PagingData<ClanMap>>

    /** Карта захватов целиком. Файл около 1 МБ, разбирается не на главном потоке. */
    suspend fun getGlobalMap(): DataResult<GlobalMap>

    companion object {
        const val DEFAULT_HISTORY_COUNT = 50
    }
}

internal class NetworkClanRepository @Inject constructor(
    private val network: ClanDataSource,
    private val players: PlayerRepository,
    private val myProfile: MyProfileRepository,
    private val log: DataLog,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ClanRepository {
    override fun observeClans(sort: ClanSort, search: String): Flow<PagingData<ClanSummary>> =
        networkPager(PAGE_SIZE, key = { it.id }) { page, count -> network.getClans(sort, page, count, search) }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMyClans(): Flow<List<ClanSummary>> = myProfile.myPlayerId
        .distinctUntilChanged()
        .withIndex()
        .flatMapLatest { (index, playerId) ->
            val clans = if (playerId == null) flowOf(emptyList()) else observeClansOf(playerId)
            // Профиль сменился: кланы прежнего не должны висеть, пока грузятся новые.
            if (index > 0) clans.onStart { emit(emptyList()) } else clans
        }
        .catch { error ->
            if (error !is IOException && error !is SQLException) throw error
            log.warn("Could not read my clans", error)
            emit(emptyList())
        }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeClansOf(playerId: String): Flow<List<ClanSummary>> =
        observeClanTags(playerId).distinctUntilChanged().mapLatest(::loadClans)

    /** Профиля может ещё не быть в базе. Если обновить его не удалось, остаются кланы из кэша. */
    private fun observeClanTags(playerId: String): Flow<List<String>> = flow {
        players.refreshPlayer(playerId, force = false)
        emitAll(players.observePlayer(playerId).map { player -> player?.clans.orEmpty().map { it.tag } })
    }

    private suspend fun loadClans(tags: List<String>): List<ClanSummary> = coroutineScope {
        tags.map { tag -> async { network.getClan(tag).getOrNull()?.summary } }.awaitAll().filterNotNull()
    }

    override suspend fun getClan(tag: String): DataResult<ClanDetails> = network.getClan(tag)

    override suspend fun getHistory(clanId: Int, count: Int): DataResult<List<ClanHistoryPoint>> =
        network.getClanHistory(clanId, count)

    override fun observeMembers(tag: String, sort: ClanMemberSort): Flow<PagingData<Player>> =
        networkPager(PAGE_SIZE, key = { it.id }) { page, count -> network.getClanMembers(tag, sort, page, count) }

    override fun observeMaps(tag: String, sort: ClanMapSort): Flow<PagingData<ClanMap>> =
        networkPager(PAGE_SIZE, key = { it.leaderboardId }) { page, count ->
            network.getClanMaps(tag, sort, page, count)
        }

    override suspend fun getGlobalMap(): DataResult<GlobalMap> = withContext(ioDispatcher) { network.getGlobalMap() }

    private companion object {
        const val PAGE_SIZE = 30
    }
}
