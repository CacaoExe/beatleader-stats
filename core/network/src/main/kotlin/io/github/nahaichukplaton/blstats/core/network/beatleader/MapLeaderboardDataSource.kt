package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import io.github.nahaichukplaton.blstats.core.network.Page
import io.github.nahaichukplaton.blstats.core.network.http.apiCall

/**
 * Одна страница лидерборда карты: сама карта и строки этой страницы.
 *
 * В [entries] `total` — это `plays`, а `itemsPerPage` — запрошенный размер страницы: у `/leaderboard/{id}`
 * нет блока `metadata`, конец списка определяется по `plays`.
 */
data class LeaderboardPage(
    val leaderboard: MapLeaderboard,
    val entries: Page<LeaderboardEntry>,
)

/** Лидерборд карты в BeatLeader. Возвращает доменные модели, исключений не бросает. */
interface MapLeaderboardDataSource {
    /**
     * Страница лидерборда [id]. [page] с 1, [count] приводится к диапазону 1–100.
     * [country] — код страны (`FR`): только игроки этой страны, `plays` тогда тоже считается по ней.
     * `NotFound`, если лидерборда нет.
     */
    suspend fun getLeaderboard(id: String, page: Int, count: Int, country: String? = null): DataResult<LeaderboardPage>
}

internal class RetrofitMapLeaderboardDataSource(private val api: BeatLeaderBoardsApi) : MapLeaderboardDataSource {
    override suspend fun getLeaderboard(
        id: String,
        page: Int,
        count: Int,
        country: String?,
    ): DataResult<LeaderboardPage> {
        val size = count.coercePageSize()
        val countryFilter = country.toCountryFilter()
        return when (val result = apiCall { api.getLeaderboard(id, page, size, countryFilter) }) {
            is DataResult.Failure -> result
            is DataResult.Success -> {
                val dto = result.data
                val leaderboard = dto.toModelOrNull()
                if (leaderboard == null) {
                    DataResult.Failure(DataError.Unknown("Leaderboard $id has no map or difficulty"))
                } else {
                    val entries = dto.scores.orEmpty().mapNotNull { it.toModelOrNull() }
                    DataResult.Success(
                        LeaderboardPage(
                            leaderboard = leaderboard,
                            entries = Page(items = entries, page = page, itemsPerPage = size, total = dto.plays),
                        ),
                    )
                }
            }
        }
    }
}
