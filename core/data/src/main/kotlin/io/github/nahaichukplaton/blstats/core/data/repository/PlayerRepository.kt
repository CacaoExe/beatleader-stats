package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.data.model.PlayerRankingPage
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import kotlinx.coroutines.flow.Flow

/**
 * Игроки: поиск, профиль, история ранга.
 *
 * Источник правды — база: `observe…` читает кэш, `refresh…` ходит в сеть и обновляет его.
 */
interface PlayerRepository {
    /** Поиск по нику. Результаты не кэшируются. Пустой запрос даёт пустой список. */
    suspend fun search(query: String): DataResult<List<Player>>

    /** На кого подписан игрок, в порядке сервера (не больше 1000 человек). Как и поиск, не кэшируется. */
    suspend fun following(playerId: String): DataResult<List<FollowedPlayer>>

    /** Кто подписан на игрока, в порядке сервера (не больше 1000 человек). Не кэшируется. */
    suspend fun followers(playerId: String): DataResult<List<FollowedPlayer>>

    /**
     * Страница рейтинга по PP, по [PlayerRankingPage.PAGE_SIZE] игроков; [page] с 1. [country] — код страны (`FR`):
     * рейтинг только этой страны, `null` — мировой. Страница за концом рейтинга — успех без игроков. Не кэшируется.
     */
    suspend fun topPlayers(country: String?, page: Int = 1): DataResult<PlayerRankingPage>

    /** Профиль из кэша; `null`, пока игрок ни разу не загружен. */
    fun observePlayer(id: String): Flow<Player?>

    /**
     * Загружает профиль из сети в кэш.
     *
     * При `force = false` профиль, загруженный меньше 10 минут назад, не запрашивается заново: сразу успех.
     */
    suspend fun refreshPlayer(id: String, force: Boolean = true): DataResult<Unit>

    /** История ранга из кэша, от старых точек к новым. */
    fun observeRankHistory(playerId: String): Flow<List<RankHistoryPoint>>

    /** Загружает историю за [days] последних дней в кэш. */
    suspend fun refreshRankHistory(playerId: String, days: Int = DEFAULT_HISTORY_DAYS): DataResult<Unit>

    companion object {
        const val DEFAULT_HISTORY_DAYS = 50
    }
}
