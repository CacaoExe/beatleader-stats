package io.github.nahaichukplaton.blstats.feature.scores.board

import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.data.repository.MapLeaderboardRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Без состояний загрузки `asSnapshot` ждёт конца загрузки вечно. */
private val NotLoading = LoadStates(
    refresh = LoadState.NotLoading(endOfPaginationReached = true),
    prepend = LoadState.NotLoading(endOfPaginationReached = true),
    append = LoadState.NotLoading(endOfPaginationReached = true),
)

/**
 * [MapLeaderboardRepository] в памяти: весь список одной страницей, при [country] остаются игроки этой страны.
 * Число результатов по стране считается по списку.
 */
class FakeMapLeaderboardRepository(
    private val leaderboard: MapLeaderboard,
    private val entries: List<LeaderboardEntry>,
) : MapLeaderboardRepository {
    /** Если задана, [getLeaderboard] завершается этой ошибкой. */
    var error: DataError? = null

    /** Страны при каждом вызове [getLeaderboard]. */
    val leaderboardRequests = mutableListOf<String?>()

    /** Страны при каждом вызове [observeEntries]. */
    val entryRequests = mutableListOf<String?>()

    override suspend fun getLeaderboard(id: String, country: String?): DataResult<MapLeaderboard> {
        leaderboardRequests += country
        error?.let { return DataResult.Failure(it) }
        return if (id != leaderboard.id) {
            DataResult.Failure(DataError.NotFound)
        } else {
            DataResult.Success(leaderboard.copy(totalPlays = filtered(country).size))
        }
    }

    override fun observeEntries(id: String, country: String?): Flow<PagingData<LeaderboardEntry>> {
        entryRequests += country
        return flowOf(PagingData.from(filtered(country), sourceLoadStates = NotLoading))
    }

    private fun filtered(country: String?) =
        entries.filter { country == null || it.player.country.equals(country, ignoreCase = true) }
}
