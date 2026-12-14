package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.PagingData
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import kotlinx.coroutines.flow.Flow

/** Скоры игрока. */
interface ScoreRepository {
    /**
     * Постраничный список скоров: кэш в базе, догрузка из сети по мере прокрутки.
     *
     * [search] — поиск по названию, исполнителю и мапперу на сервере; у каждого запроса свой кэш.
     * Запрос должен быть уже обрезан и не пуст (иначе передавайте `null`): это обязанность вызывающего.
     */
    fun observeScores(playerId: String, sort: ScoreSort, search: String? = null): Flow<PagingData<Score>>

    /**
     * Лучшие скоры игрока по PP одним списком — для сравнения игроков.
     *
     * Берутся из сети и кладутся в кэш; если сеть недоступна, возвращаются закэшированные. При `force = false`
     * топ, загруженный меньше 10 минут назад, берётся из кэша без запроса.
     * [count] приводится к диапазону 1–[MAX_TOP_SCORES].
     */
    suspend fun getTopScores(playerId: String, count: Int, force: Boolean = true): DataResult<List<Score>>

    /** Скор по ID — для экрана деталей. `NotFound`, если такого скора нет. */
    suspend fun getScore(scoreId: Long): DataResult<Score>

    /** Подробная статистика скора. `NotFound`, если для скора её нет. */
    suspend fun getScoreStats(scoreId: Long): DataResult<ScoreStats>

    /**
     * Скор игрока на конкретной карте — для сравнения.
     *
     * Если игрок карту не играл, это успех с `null`, а не ошибка. При `force = false` ответ (в том числе «не играл»),
     * полученный меньше 10 минут назад, берётся из кэша без запроса.
     */
    suspend fun getScoreOnMap(playerId: String, key: LeaderboardKey, force: Boolean = true): DataResult<Score?>

    /** Самый новый скор игрока из кэша без сети; `null`, если в кэше скоров игрока нет. */
    suspend fun getLatestScore(playerId: String): Score?

    /** Подгружает самый новый скор игрока в кэш (один запрос) — для виджета. */
    suspend fun refreshLatestScore(playerId: String): DataResult<Unit> = DataResult.Success(Unit)

    /** Топ игрока из кэша без сети; `null`, если он для такого [count] ещё не загружался. */
    suspend fun getCachedTopScores(playerId: String, count: Int): List<Score>?

    /** Скор игрока на карте из кэша без сети, независимо от возраста данных. */
    suspend fun getCachedScoreOnMap(playerId: String, key: LeaderboardKey): CachedScoreOnMap

    companion object {
        /** Наибольший размер страницы API BeatLeader. */
        const val MAX_TOP_SCORES = 100
    }
}

/** Что кэш знает о скоре игрока на карте. */
sealed interface CachedScoreOnMap {
    /** Скор ни разу не запрашивался. */
    data object Unknown : CachedScoreOnMap

    /** Игрок карту не играл (так ответил сервер). */
    data object NotPlayed : CachedScoreOnMap

    data class Played(val score: Score) : CachedScoreOnMap
}
