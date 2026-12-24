package io.github.nahaichukplaton.blstats.feature.clans

import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.data.repository.ClanRepository
import io.github.nahaichukplaton.blstats.core.model.ClanDetails
import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.ClanMap
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.core.model.Player
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

private val Idle = LoadState.NotLoading(endOfPaginationReached = true)

/** [ClanRepository] в памяти: каждый список отдаётся одной страницей. */
class FakeClanRepository(
    private val clans: List<ClanSummary> = emptyList(),
    private val details: List<ClanDetails> = emptyList(),
    private val members: List<Player> = emptyList(),
    private val maps: List<ClanMap> = emptyList(),
    private val history: List<ClanHistoryPoint> = emptyList(),
    private val globalMap: GlobalMap = GlobalMap(points = emptyList(), clans = emptyList()),
) : ClanRepository {
    /** Кланы закреплённого профиля; тест задаёт их сам. */
    val myClans = MutableStateFlow<List<ClanSummary>>(emptyList())

    /** Пока задана, [getHistory] завершается этой ошибкой. */
    var historyError: DataError? = null

    /** Пока задана, [getGlobalMap] завершается этой ошибкой. */
    var globalMapError: DataError? = null

    /** Сортировка и поиск при каждом вызове [observeClans]. */
    val rankingQueries = mutableListOf<Pair<ClanSort, String>>()

    /** Сортировки при каждом вызове [observeMembers]. */
    val memberSorts = mutableListOf<ClanMemberSort>()

    /** Сортировки при каждом вызове [observeMaps]. */
    val mapSorts = mutableListOf<ClanMapSort>()

    /** ID кланов при каждом вызове [getHistory]. */
    val historyRequests = mutableListOf<Int>()

    /** Сколько раз запрошена карта захватов. */
    var globalMapRequests = 0
        private set

    /** Пока задана, [getClan] завершается этой ошибкой. */
    var error: DataError? = null

    /** Теги при каждом вызове [getClan]. */
    val clanRequests = mutableListOf<String>()

    /** Теги при каждом вызове [observeMembers]. */
    val memberRequests = mutableListOf<String>()

    /** Теги при каждом вызове [observeMaps]. */
    val mapRequests = mutableListOf<String>()

    /** Сколько раз открыт поток рейтинга. */
    var rankingRequests = 0
        private set

    // Состояния загрузки заданы явно: без них `asSnapshot` ждёт завершения загрузки и не возвращается.
    private fun <T : Any> pageOf(items: List<T>): PagingData<T> =
        PagingData.from(items, sourceLoadStates = LoadStates(Idle, Idle, Idle))

    override fun observeClans(sort: ClanSort, search: String): Flow<PagingData<ClanSummary>> {
        rankingRequests++
        rankingQueries += sort to search
        return flowOf(pageOf(clans))
    }

    override fun observeMyClans(): Flow<List<ClanSummary>> = myClans

    override suspend fun getClan(tag: String): DataResult<ClanDetails> {
        clanRequests += tag
        error?.let { return DataResult.Failure(it) }
        val found = details.firstOrNull { it.summary.tag == tag }
        return if (found != null) DataResult.Success(found) else DataResult.Failure(DataError.NotFound)
    }

    override fun observeMembers(tag: String, sort: ClanMemberSort): Flow<PagingData<Player>> {
        memberRequests += tag
        memberSorts += sort
        return flowOf(pageOf(members))
    }

    override fun observeMaps(tag: String, sort: ClanMapSort): Flow<PagingData<ClanMap>> {
        mapRequests += tag
        mapSorts += sort
        return flowOf(pageOf(maps))
    }

    override suspend fun getHistory(clanId: Int, count: Int): DataResult<List<ClanHistoryPoint>> {
        historyRequests += clanId
        return historyError?.let { DataResult.Failure(it) } ?: DataResult.Success(history.takeLast(count))
    }

    override suspend fun getGlobalMap(): DataResult<GlobalMap> {
        globalMapRequests++
        return globalMapError?.let { DataResult.Failure(it) } ?: DataResult.Success(globalMap)
    }
}
