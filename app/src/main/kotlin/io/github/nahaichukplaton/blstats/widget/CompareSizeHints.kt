package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import java.time.Instant

/**
 * Что размер виджета сравнения не пускает.
 *
 * @property hiddenRows включённые параметры, которые не помещаются, в порядке переключателей на экране.
 * @property fits выключенные параметры, которые при включении поместились бы и не вытеснили бы показанное.
 */
data class CompareSizeHints(
    val hiddenRows: List<CompareOption>,
    val fits: Set<CompareOption> = emptySet(),
) {
    val isEmpty: Boolean get() = hiddenRows.isEmpty()
}

private val SAMPLE_WEEKLY_A = WidgetChange("+60.10", WidgetTrend.Up, "60.10")
private val SAMPLE_WEEKLY_B = WidgetChange("\u221212.30", WidgetTrend.Down, "12.30")
private val SAMPLE_PLAYER_A = ComparePlayer("1", "PlayerOne", "9,999.99", "#9,999", weeklyPp = SAMPLE_WEEKLY_A)
private val SAMPLE_PLAYER_B = ComparePlayer("2", "PlayerTwo", "9,687.59", "#9,999", weeklyPp = SAMPLE_WEEKLY_B)

private val SAMPLE_READY = CompareWidgetState.Ready(
    a = SAMPLE_PLAYER_A,
    b = SAMPLE_PLAYER_B,
    ppDifference = WidgetChange("+312.40", WidgetTrend.Up, "312.40"),
    leader = CompareSide.A,
    wins = "23 : 17",
    opponentId = "2",
    meId = "1",
    lastScore = CompareLastScore(
        scoreId = 1,
        song = "Song",
        coverUrl = null,
        opponentAccuracy = "97.12%",
        mine = CompareMyScore.Played("96.40%", WidgetChange("−0.72%", WidgetTrend.Down, "0.72%")),
    ),
    updatedAt = Instant.EPOCH,
)

/**
 * Предупреждения для экрана настройки виджета сравнения. Считаются по данным, у которых недостающее (счёт, последний
 * скор, время) заполнено образцом: экрану нужно знать, что размер не вместит строку, даже если данных пока нет.
 * Нет данных (нет пары, загрузка) — берётся образец целиком.
 */
fun compareSizeHints(
    config: CompareWidgetConfig,
    state: CompareWidgetState,
    size: DpSize,
    fontScale: Float,
): CompareSizeHints {
    val real = state as? CompareWidgetState.Ready
    val ready = real?.copy(
        a = real.a.copy(weeklyPp = real.a.weeklyPp ?: SAMPLE_PLAYER_A.weeklyPp),
        b = real.b.copy(weeklyPp = real.b.weeklyPp ?: SAMPLE_PLAYER_B.weeklyPp),
        wins = real.wins ?: SAMPLE_READY.wins,
        lastScore = real.lastScore ?: SAMPLE_READY.lastScore,
        updatedAt = real.updatedAt ?: SAMPLE_READY.updatedAt,
    ) ?: SAMPLE_READY
    val layout = compareLayout(config, ready, size, fontScale)
    val hidden = CompareOption.entries.filter { it in layout.hidden }
    val fits = fittingOptions(
        options = CompareOption.entries,
        config = config,
        current = layout,
        enable = { c, option -> c.with(option) },
        layoutOf = { compareLayout(it, ready, size, fontScale) },
        isHidden = { after, option -> option in after.hidden },
        degrades = { after, before -> after.degrades(before) },
    )
    return CompareSizeHints(hidden, fits)
}

/** Что включить в настройке: параметр, у которого переключатель сейчас выключен. */
private fun CompareWidgetConfig.with(option: CompareOption): CompareWidgetConfig? = when (option) {
    CompareOption.Avatars -> copy(showAvatars = true).takeIf { !showAvatars }
    CompareOption.Names -> copy(showNames = true).takeIf { !showNames }
    CompareOption.Pp -> copy(showPp = true).takeIf { !showPp }
    CompareOption.WeeklyChange -> copy(showWeeklyChange = true).takeIf { !showWeeklyChange }
    CompareOption.Ranks -> copy(showRanks = true).takeIf { !showRanks }
    CompareOption.PpDifference -> copy(showPpDifference = true).takeIf { !showPpDifference }
    CompareOption.Wins -> copy(showWins = true).takeIf { !showWins }
    CompareOption.LastScore -> copy(showLastScore = true).takeIf { !showLastScore }
    CompareOption.UpdatedAt -> copy(showUpdatedAt = true).takeIf { !showUpdatedAt }
}

/** Эта раскладка хуже [before]: пропала показанная строка или строка скора стала короче. */
private fun CompareLayout.degrades(before: CompareLayout): Boolean {
    val rows = listOf(
        before.showAvatars to showAvatars,
        before.showNames to showNames,
        before.showPp to showPp,
        before.showWeekly to showWeekly,
        before.showRanks to showRanks,
        before.showPpDifference to showPpDifference,
        before.showWins to showWins,
        before.showLastScore to showLastScore,
        before.showUpdatedAt to showUpdatedAt,
    )
    return rows.any { (was, now) -> was && !now } ||
        before.tinyWins && !tinyWins && !showWins ||
        before.showLastScore && scoreDetail != before.scoreDetail
}

/** Только то, от чего зависит [compareLayout]: ключ для `remember`, чтобы цвета и непрозрачность его не сбрасывали. */
internal fun CompareWidgetConfig.layoutOnly(): CompareWidgetConfig = CompareWidgetConfig(
    textSize = textSize,
    showAvatars = showAvatars,
    showNames = showNames,
    showPp = showPp,
    showWeeklyChange = showWeeklyChange,
    showRanks = showRanks,
    showPpDifference = showPpDifference,
    showWins = showWins,
    showLastScore = showLastScore,
    showUpdatedAt = showUpdatedAt,
)
