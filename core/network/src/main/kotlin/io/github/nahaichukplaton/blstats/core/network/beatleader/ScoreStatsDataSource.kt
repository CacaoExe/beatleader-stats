package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.HandStats
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.core.model.map
import io.github.nahaichukplaton.blstats.core.network.http.apiCall
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import kotlin.time.Duration.Companion.seconds

/** Скорстаты с CDN BeatLeader (`cdn.scorestats.beatleader.xyz`). */
interface ScoreStatsDataSource {
    /** Подробная статистика скора. `NotFound`, если для скора её нет. */
    suspend fun getScoreStats(scoreId: Long): DataResult<ScoreStats>
}

internal interface ScoreStatsApi {
    @GET("{scoreId}.json")
    suspend fun getScoreStats(@Path("scoreId") scoreId: Long): ScoreStatsDto
}

@Serializable
internal data class ScoreStatsDto(
    val hitTracker: HitTrackerDto = HitTrackerDto(),
    val accuracyTracker: AccuracyTrackerDto = AccuracyTrackerDto(),
    val winTracker: WinTrackerDto = WinTrackerDto(),
    val scoreGraphTracker: ScoreGraphTrackerDto = ScoreGraphTrackerDto(),
)

@Serializable
internal data class HitTrackerDto(
    val maxCombo: Int = 0,
    val leftTiming: Double = 0.0,
    val rightTiming: Double = 0.0,
    val leftMiss: Int = 0,
    val rightMiss: Int = 0,
    val leftBadCuts: Int = 0,
    val rightBadCuts: Int = 0,
    val leftBombs: Int = 0,
    val rightBombs: Int = 0,
)

@Serializable
internal data class AccuracyTrackerDto(
    val accLeft: Double = 0.0,
    val accRight: Double = 0.0,
    val leftPreswing: Double = 0.0,
    val rightPreswing: Double = 0.0,
    val leftPostswing: Double = 0.0,
    val rightPostswing: Double = 0.0,
    val gridAcc: List<Double> = emptyList(),
    val fcAcc: Double = 0.0,
)

@Serializable
internal data class WinTrackerDto(
    val won: Boolean = false,
    val failTime: Double = 0.0,
    val nbOfPause: Int = 0,
    val totalPauseDuration: Double = 0.0,
)

@Serializable
internal data class ScoreGraphTrackerDto(
    val graph: List<Double> = emptyList(),
)

internal fun ScoreStatsDto.toModel(): ScoreStats = ScoreStats(
    left = HandStats(
        averageCut = accuracyTracker.accLeft,
        misses = hitTracker.leftMiss,
        badCuts = hitTracker.leftBadCuts,
        bombCuts = hitTracker.leftBombs,
        timing = hitTracker.leftTiming,
        preswing = accuracyTracker.leftPreswing,
        postswing = accuracyTracker.leftPostswing,
    ),
    right = HandStats(
        averageCut = accuracyTracker.accRight,
        misses = hitTracker.rightMiss,
        badCuts = hitTracker.rightBadCuts,
        bombCuts = hitTracker.rightBombs,
        timing = hitTracker.rightTiming,
        preswing = accuracyTracker.rightPreswing,
        postswing = accuracyTracker.rightPostswing,
    ),
    gridAccuracy = accuracyTracker.gridAcc,
    fcAccuracy = accuracyTracker.fcAcc,
    accuracyGraph = scoreGraphTracker.graph,
    maxCombo = hitTracker.maxCombo,
    pauseCount = winTracker.nbOfPause,
    pauseDuration = winTracker.totalPauseDuration.seconds,
    won = winTracker.won,
    failTime = if (winTracker.won) null else winTracker.failTime.seconds,
)

internal class RetrofitScoreStatsDataSource(private val api: ScoreStatsApi) : ScoreStatsDataSource {
    override suspend fun getScoreStats(scoreId: Long): DataResult<ScoreStats> =
        apiCall { api.getScoreStats(scoreId) }.map { it.toModel() }
}
