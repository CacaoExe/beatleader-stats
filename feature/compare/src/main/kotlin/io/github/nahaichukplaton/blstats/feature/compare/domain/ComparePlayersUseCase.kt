package io.github.nahaichukplaton.blstats.feature.compare.domain

import io.github.nahaichukplaton.blstats.core.data.repository.CachedScoreOnMap
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.model.ComparisonResult
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.Score
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject

/**
 * Сравнивает двух игроков на картах из их топов.
 *
 * Берёт топ-N скоров каждого по PP. Карта с одинаковым ключом (hash + сложность + режим) в обоих
 * топах — общая. Для карты, которая есть в топе только у одного, скор второго догружается
 * отдельным запросом: он мог её играть, просто она не попала в его топ.
 *
 * Данные, загруженные меньше 10 минут назад, повторно не запрашиваются (см. репозитории), поэтому
 * повторное открытие пары почти не ходит в сеть. [cached] собирает результат только из кэша.
 *
 * Победителей, разницу точности и PP считает сам [ComparisonResult].
 */
class ComparePlayersUseCase @Inject constructor(
    private val playerRepository: PlayerRepository,
    private val scoreRepository: ScoreRepository,
) {
    /**
     * @param topCount сколько лучших скоров каждого игрока брать.
     * @param force `true` — игнорировать свежесть кэша и запросить всё заново.
     * @return карты в порядке топа игрока A, затем карты только из топа игрока B. Любая ошибка
     * загрузки, включая догрузку отдельного скора, делает ошибкой всё сравнение: иначе карта,
     * по которой запрос не прошёл, выглядела бы как «второй не играл».
     */
    suspend operator fun invoke(
        playerAId: String,
        playerBId: String,
        topCount: Int = DEFAULT_TOP_COUNT,
        force: Boolean = false,
    ): DataResult<ComparisonResult> = coroutineScope {
        val sideA = async { loadSide(playerAId, topCount, force) }
        val sideB = async { loadSide(playerBId, topCount, force) }
        val a = sideA.await()
        val b = sideB.await()
        when (a) {
            is DataResult.Failure -> a
            is DataResult.Success -> when (b) {
                is DataResult.Failure -> b
                is DataResult.Success -> compare(a.data, b.data, force)
            }
        }
    }

    /**
     * Результат только из кэша, без сети и независимо от возраста данных.
     *
     * @return `null`, если в кэше нет чего-то нужного: профиля, топа или скора на карте, о котором
     * неизвестно, играл ли его второй игрок. Неполный результат показывал бы «не играл» там, где это неверно.
     */
    suspend fun cached(
        playerAId: String,
        playerBId: String,
        topCount: Int = DEFAULT_TOP_COUNT,
    ): ComparisonResult? {
        val a = cachedSide(playerAId, topCount)
        val b = cachedSide(playerBId, topCount)
        if (a == null || b == null) return null
        val missingB = cachedLookUp(b.player.id, a.scores.keys - b.scores.keys)
        val missingA = cachedLookUp(a.player.id, b.scores.keys - a.scores.keys)
        return if (missingA == null || missingB == null) null else assemble(a, b, missingA, missingB)
    }

    private class Side(val player: Player, val scores: Map<LeaderboardKey, Score>)

    private suspend fun cachedSide(playerId: String, topCount: Int): Side? {
        val player = playerRepository.observePlayer(playerId).first()
        val top = player?.let { scoreRepository.getCachedTopScores(playerId, topCount) }
        return if (player != null && top != null) Side(player, top.associateBy { it.key }) else null
    }

    private suspend fun cachedLookUp(playerId: String, keys: Set<LeaderboardKey>): Map<LeaderboardKey, Score>? {
        val found = HashMap<LeaderboardKey, Score>()
        for (key in keys) {
            when (val cached = scoreRepository.getCachedScoreOnMap(playerId, key)) {
                CachedScoreOnMap.Unknown -> return null
                CachedScoreOnMap.NotPlayed -> Unit
                is CachedScoreOnMap.Played -> found[key] = cached.score
            }
        }
        return found
    }

    private suspend fun loadSide(playerId: String, topCount: Int, force: Boolean): DataResult<Side> {
        // Профиль обновляем, но при неудаче довольствуемся кэшем: для сравнения важнее скоры.
        val refresh = playerRepository.refreshPlayer(playerId, force)
        val player = playerRepository.observePlayer(playerId).first()
        return when {
            player == null -> DataResult.Failure((refresh as? DataResult.Failure)?.error ?: DataError.NotFound)
            else -> when (val top = scoreRepository.getTopScores(playerId, topCount, force)) {
                is DataResult.Success -> DataResult.Success(Side(player, top.data.associateBy { it.key }))
                is DataResult.Failure -> top
            }
        }
    }

    private suspend fun compare(a: Side, b: Side, force: Boolean): DataResult<ComparisonResult> {
        val missingB = lookUp(b.player.id, a.scores.keys - b.scores.keys, force)
        val missingA = lookUp(a.player.id, b.scores.keys - a.scores.keys, force)
        return when (missingB) {
            is DataResult.Failure -> missingB
            is DataResult.Success -> when (missingA) {
                is DataResult.Failure -> missingA
                is DataResult.Success ->
                    DataResult.Success(assemble(a, b, missingA = missingA.data, missingB = missingB.data))
            }
        }
    }

    private fun assemble(
        a: Side,
        b: Side,
        missingA: Map<LeaderboardKey, Score>,
        missingB: Map<LeaderboardKey, Score>,
    ): ComparisonResult {
        val scoresA = a.scores + missingA
        val scoresB = b.scores + missingB
        val keys = a.scores.keys + b.scores.keys
        val maps = keys.mapNotNull { key -> mapComparison(scoresA[key], scoresB[key]) }
        return ComparisonResult(a.player, b.player, maps)
    }

    private fun mapComparison(scoreA: Score?, scoreB: Score?): MapComparison? {
        val any = scoreA ?: scoreB ?: return null
        return MapComparison(map = any.map, difficulty = any.difficulty, scoreA = scoreA, scoreB = scoreB)
    }

    /** Скоры игрока на картах [keys]; карты, которые он не играл, в результат не попадают. */
    private suspend fun lookUp(
        playerId: String,
        keys: Set<LeaderboardKey>,
        force: Boolean,
    ): DataResult<Map<LeaderboardKey, Score>> = coroutineScope {
        val permits = Semaphore(MAX_PARALLEL_LOOKUPS)
        val results = keys.map { key ->
            async { permits.withPermit { key to scoreRepository.getScoreOnMap(playerId, key, force) } }
        }.awaitAll()

        val failure = results.firstNotNullOfOrNull { (_, result) -> result as? DataResult.Failure }
        failure ?: DataResult.Success(
            results.mapNotNull { (key, result) ->
                (result as? DataResult.Success)?.data?.let { key to it }
            }.toMap(),
        )
    }

    companion object {
        /** Одна страница API BeatLeader. */
        const val DEFAULT_TOP_COUNT = 50

        /** Лимит BeatLeader — около 50 запросов за 10 секунд, поэтому догружаем понемногу. */
        const val MAX_PARALLEL_LOOKUPS = 4
    }
}
