package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.Page
import io.github.nahaichukplaton.blstats.core.network.http.apiCall

/** Сетевой доступ к BeatLeader. Возвращает доменные модели, исключений не бросает. */
interface BeatLeaderDataSource {
    /** Поиск игроков по нику. [page] с 1, [count] приводится к диапазону 1–100. */
    suspend fun searchPlayers(
        query: String,
        page: Int = 1,
        count: Int = DEFAULT_SEARCH_PAGE_SIZE,
    ): DataResult<Page<Player>>

    /**
     * Профиль игрока. `NotFound`, если игрока нет.
     *
     * Для короткого Oculus ID в ответе приходит основной (Steam) ID — он может не совпасть с запрошенным.
     */
    suspend fun getPlayer(id: String): DataResult<Player>

    /**
     * На кого подписан игрок, в порядке сервера: страницы по 100, но не больше 1000 человек.
     * Ошибка на любой странице — ошибка всего запроса. Список открытый, вход в аккаунт не нужен.
     */
    suspend fun getFollowing(playerId: String): DataResult<List<FollowedPlayer>>

    /**
     * Первые [FOLLOWED_ACTIVITY_LIMIT] подписок игрока в порядке сервера одним запросом (одна страница).
     * Для Followed Activity: там на каждого подписанного идут свои запросы, поэтому список ограничен.
     */
    suspend fun getFollowingLimited(playerId: String): DataResult<List<FollowedPlayer>>

    /**
     * Кто подписан на игрока, в порядке сервера: страницы по 100, но не больше 1000 человек.
     * Ошибка на любой странице — ошибка всего запроса. Список открытый, вход в аккаунт не нужен.
     */
    suspend fun getFollowers(playerId: String): DataResult<List<FollowedPlayer>>

    /**
     * Страница рейтинга по PP. [page] с 1, [count] приводится к диапазону 1–100.
     * [country] — код страны (`FR`), тогда это рейтинг только этой страны; `null` — мировой.
     * За концом рейтинга страница пустая, а `total` остаётся верным.
     */
    suspend fun getTopPlayers(
        page: Int = 1,
        count: Int = DEFAULT_TOP_PLAYERS_COUNT,
        country: String? = null,
    ): DataResult<Page<Player>>

    /**
     * Страница скоров игрока. [page] с 1, [count] приводится к диапазону 1–100.
     * [search] — поиск по названию, исполнителю и мапперу; `null` — без поиска.
     */
    suspend fun getPlayerScores(
        playerId: String,
        sort: ScoreSort,
        page: Int = 1,
        count: Int = DEFAULT_SCORES_PAGE_SIZE,
        search: String? = null,
    ): DataResult<Page<Score>>

    /**
     * Скор по ID. `NotFound`, если такого скора нет.
     *
     * В этом ответе API не отдаёт bpm карты, поэтому `map.bpm` равен 0.
     */
    suspend fun getScore(scoreId: Long): DataResult<Score>

    /** История ранга за [days] последних дней, от старых точек к новым. Для неизвестного игрока — пустой список. */
    suspend fun getRankHistory(playerId: String, days: Int): DataResult<List<RankHistoryPoint>>

    /**
     * Скор игрока на карте. Если игрок карту не играл — успех с `null`.
     *
     * API не возвращает данные карты, поэтому [map] и [difficulty] передаёт вызывающий
     * (например, из скора другого игрока) — они и попадут в результат.
     */
    suspend fun getScoreOnMap(playerId: String, map: MapInfo, difficulty: MapDifficulty): DataResult<Score?>

    companion object {
        const val DEFAULT_SEARCH_PAGE_SIZE = 50
        const val DEFAULT_SCORES_PAGE_SIZE = 50
        const val DEFAULT_TOP_PLAYERS_COUNT = 50
        const val MAX_PAGE_SIZE = 100

        /**
         * Сколько подписок берёт Followed Activity (первые в порядке сервера). Каждая подписка стоит запроса
         * скоров и запроса профиля, а список подписок читается одной страницей. Не больше [MAX_PAGE_SIZE].
         */
        const val FOLLOWED_ACTIVITY_LIMIT = 100
    }
}

internal class RetrofitBeatLeaderDataSource(private val api: BeatLeaderApi) : BeatLeaderDataSource {
    override suspend fun searchPlayers(query: String, page: Int, count: Int): DataResult<Page<Player>> =
        apiCall { api.searchPlayers(search = query, page = page, count = count.coercePageSize()) }
            .map { dto -> dto.metadata.toPage(dto.data.map { it.toModel() }) }

    override suspend fun getPlayer(id: String): DataResult<Player> = apiCall { api.getPlayer(id) }.map { it.toModel() }

    override suspend fun getFollowing(playerId: String): DataResult<List<FollowedPlayer>> =
        api.readAllFollowed(playerId, TYPE_FOLLOWING)

    override suspend fun getFollowingLimited(playerId: String): DataResult<List<FollowedPlayer>> =
        api.readAllFollowed(
            playerId,
            TYPE_FOLLOWING,
            maxPages = 1,
            limit = BeatLeaderDataSource.FOLLOWED_ACTIVITY_LIMIT,
        )

    override suspend fun getFollowers(playerId: String): DataResult<List<FollowedPlayer>> =
        api.readAllFollowed(playerId, TYPE_FOLLOWERS)

    override suspend fun getTopPlayers(page: Int, count: Int, country: String?): DataResult<Page<Player>> = apiCall {
        api.getPlayers(
            sortBy = SORT_BY_PP,
            order = ORDER_DESC,
            page = page,
            count = count.coercePageSize(),
            countries = country.toCountryFilter(),
        )
    }.map { dto -> dto.metadata.toPage(dto.data.map { it.toModel() }) }

    override suspend fun getPlayerScores(
        playerId: String,
        sort: ScoreSort,
        page: Int,
        count: Int,
        search: String?,
    ): DataResult<Page<Score>> = apiCall {
        api.getPlayerScores(
            playerId = playerId,
            sortBy = sort.sortBy,
            order = sort.order,
            page = page,
            count = count.coercePageSize(),
            search = search,
        )
    }.map { dto -> dto.metadata.toPage(dto.data.mapNotNull { it.toModelOrNull(playerId) }) }

    override suspend fun getScore(scoreId: Long): DataResult<Score> =
        when (val result = apiCall { api.getScore(scoreId) }) {
            is DataResult.Failure -> result
            is DataResult.Success ->
                result.data.toModelOrNull()
                    ?.let { DataResult.Success(it) }
                    ?: DataResult.Failure(DataError.Unknown("Score $scoreId has no map or difficulty"))
        }

    override suspend fun getRankHistory(playerId: String, days: Int): DataResult<List<RankHistoryPoint>> =
        apiCall { api.getHistory(playerId, count = days) }.map { it.toModel() }

    override suspend fun getScoreOnMap(
        playerId: String,
        map: MapInfo,
        difficulty: MapDifficulty,
    ): DataResult<Score?> {
        val result = apiCall {
            api.getScoreOnMap(playerId, map.hash, difficulty.difficulty.apiName, difficulty.mode)
        }
        return when {
            // 404 здесь штатная ситуация: игрок карту не играл.
            result is DataResult.Failure && result.error == DataError.NotFound -> DataResult.Success(null)
            else -> result.map { it.toModel(playerId, map, difficulty) }
        }
    }

    private val ScoreSort.sortBy: String
        get() = when (this) {
            ScoreSort.Top -> "pp"
            ScoreSort.Recent -> "date"
            ScoreSort.Accuracy -> "acc"
            ScoreSort.Stars -> "stars"
            ScoreSort.Rank -> "rank"
            ScoreSort.Mistakes -> "mistakes"
            ScoreSort.Pauses -> "pauses"
        }

    private val ScoreSort.order: String
        get() = if (this == ScoreSort.Rank) ORDER_ASC else ORDER_DESC

    private companion object {
        const val ORDER_DESC = "desc"
        const val ORDER_ASC = "asc"
        const val TYPE_FOLLOWING = "Following"
        const val TYPE_FOLLOWERS = "Followers"
        const val SORT_BY_PP = "pp"
    }
}

private const val MAX_FOLLOWED_PAGES = 10

internal fun Int.coercePageSize(): Int = coerceIn(1, BeatLeaderDataSource.MAX_PAGE_SIZE)

/** Код страны для параметра `countries`: без пробелов, в нижнем регистре; пустой код значит «без фильтра». */
internal fun String?.toCountryFilter(): String? = this?.trim()?.takeIf(String::isNotEmpty)?.lowercase()

// shortcut: до 1000 человек, если понадобится больше — постраничный список на экране
private suspend fun BeatLeaderApi.readAllFollowed(
    playerId: String,
    type: String,
    maxPages: Int = MAX_FOLLOWED_PAGES,
    limit: Int = Int.MAX_VALUE,
): DataResult<List<FollowedPlayer>> {
    val all = mutableListOf<FollowedPlayer>()
    for (page in 1..maxPages) {
        val result = apiCall {
            getFollowers(playerId, type = type, page = page, count = BeatLeaderDataSource.MAX_PAGE_SIZE)
        }
        when (result) {
            is DataResult.Failure -> return result
            is DataResult.Success -> {
                val items = result.data.data
                all += items.map { it.toModel() }
                if (items.size < BeatLeaderDataSource.MAX_PAGE_SIZE) break
            }
        }
    }
    // Список мог сдвинуться между запросами: игрок попадает на две страницы, а id — ключ в LazyColumn.
    return DataResult.Success(all.distinctBy { it.id }.take(limit))
}
