package io.github.nahaichukplaton.blstats.feature.maps.component

import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.BeatMapDifficulty
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

/** Карты для превью: рейтинговая с дополнительным режимом и обычная. */
@Suppress("MagicNumber") // Выдуманные значения для превью.
internal object PreviewMaps {
    val ranked = map(
        "Neon Skyline",
        difficulty(Difficulty.Normal, 4.61),
        difficulty(Difficulty.Hard, 6.56),
        difficulty(Difficulty.Expert, 8.69),
        difficulty(Difficulty.ExpertPlus, 10.86),
        difficulty(Difficulty.ExpertPlus, null, mode = "Lawless"),
    )
    val unranked = map("Paper Lanterns", difficulty(Difficulty.Hard, null), difficulty(Difficulty.Expert, null))

    private fun difficulty(difficulty: Difficulty, stars: Double?, mode: String = StandardMode) = BeatMapDifficulty(
        leaderboardId = "$mode-$difficulty",
        difficulty = MapDifficulty(difficulty, mode, stars, ranked = stars != null),
        attempts = 100 * difficulty.apiValue,
    )

    private fun map(name: String, vararg difficulties: BeatMapDifficulty) = BeatMap(
        id = name,
        info = MapInfo(
            hash = name,
            name = name,
            subName = "",
            author = "Demo Artist",
            mapper = "Demo Mapper",
            coverUrl = null,
            bpm = 174.0,
            duration = 123.seconds,
        ),
        uploadedAt = Instant.ofEpochSecond(1_762_732_800),
        difficulties = difficulties.toList(),
    )
}
