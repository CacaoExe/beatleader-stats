package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.beatleader.MapLeaderboardDataSource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Лидерборд одной карты: сведения о карте и постраничный список результатов.
 *
 * Не кэшируется в Room. Список большой (тысячи строк на популярной карте), меняется с каждым новым результатом
 * и только читается, а сравнивать его офлайн не с чем: так же устроен и мировой рейтинг игроков, он тоже идёт
 * напрямую из сети. Ошибка страницы приходит в UI как `LoadState.Error` с [DataErrorException] внутри.
 */
interface MapLeaderboardRepository {
    /**
     * Сведения о карте и число результатов. [country] — код страны (`FR`): `totalPlays` тогда считается
     * по этой стране. Это отдельный запрос минимального размера, но он считается в лимит API, как и страницы.
     */
    suspend fun getLeaderboard(id: String, country: String? = null): DataResult<MapLeaderboard>

    /**
     * Результаты лидерборда [id] по возрастанию места, страницами. [country] оставляет только игроков этой страны;
     * место (`rank`) в строке остаётся глобальным.
     */
    fun observeEntries(id: String, country: String? = null): Flow<PagingData<LeaderboardEntry>>
}

internal class NetworkMapLeaderboardRepository @Inject constructor(
    private val network: MapLeaderboardDataSource,
) : MapLeaderboardRepository {
    override suspend fun getLeaderboard(id: String, country: String?): DataResult<MapLeaderboard> =
        network.getLeaderboard(id, page = 1, count = 1, country = country).map { it.leaderboard }

    override fun observeEntries(id: String, country: String?): Flow<PagingData<LeaderboardEntry>> =
        networkPager(PAGE_SIZE, key = { it.scoreId }) { page, count ->
            network.getLeaderboard(id, page, count, country).map { it.entries }
        }

    private companion object {
        const val PAGE_SIZE = 30
    }
}
