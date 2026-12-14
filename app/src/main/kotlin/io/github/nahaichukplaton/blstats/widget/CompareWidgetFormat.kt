package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import io.github.nahaichukplaton.blstats.R

/**
 * Текст строки последнего скора соперника: «97.12% vs 96.40%» и отдельно разница «−0.72%» (у неё свой цвет).
 * Что из этого показано, решает [CompareScoreDetail] раскладки. Без моего скора: «97.12% vs not played»; пока мой
 * скор неизвестен, только точность соперника.
 *
 * @return текст и разница; разница `null`, если её нет или она не вошла.
 */
fun compareScoreText(
    context: Context,
    score: CompareLastScore,
    detail: CompareScoreDetail,
): Pair<String, String?> {
    val opponent = score.opponentAccuracy
    if (detail == CompareScoreDetail.OpponentOnly) return opponent to null
    return when (val mine = score.mine) {
        is CompareMyScore.Played -> context.getString(R.string.widget_compare_vs, opponent, mine.accuracy) to
            mine.diff.text.takeIf { detail == CompareScoreDetail.Full }
        CompareMyScore.NotPlayed -> {
            val notPlayed = context.getString(R.string.widget_compare_not_played)
            context.getString(R.string.widget_compare_vs, opponent, notPlayed) to null
        }
        CompareMyScore.Unknown -> opponent to null
    }
}

/** Разница PP так, как её показывает раскладка (у `Tiny` без « pp»). */
fun compareDiffText(context: Context, ready: CompareWidgetState.Ready, layout: CompareLayout): String = when {
    layout.diffPhrase -> compareDiffPhrase(context, ready)
    layout.showDiffUnit -> context.getString(R.string.widget_pp, ready.ppDifference.text)
    else -> layout.diffNumber(ready.ppDifference.text)
}

/**
 * Разница PP фразой для меня: «▲ 520.50 pp ahead», «▼ 520.50 pp behind», при равенстве «Tied». Число без знака,
 * направление берётся из [WidgetChange.trend].
 *
 * @param withArrow со стрелкой (на экране) или без неё (для TalkBack).
 */
fun compareDiffPhrase(context: Context, ready: CompareWidgetState.Ready, withArrow: Boolean = true): String {
    val change = ready.ppDifference
    return when (change.trend) {
        WidgetTrend.Up -> context.getString(
            if (withArrow) R.string.widget_compare_ahead else R.string.widget_compare_ahead_description,
            change.amount,
        )
        WidgetTrend.Down -> context.getString(
            if (withArrow) R.string.widget_compare_behind else R.string.widget_compare_behind_description,
            change.amount,
        )
        WidgetTrend.Flat -> context.getString(R.string.widget_compare_tied)
    }
}

/** Фраза для TalkBack: без стрелки («▲» читалось бы как название фигуры). */
fun compareDiffDescription(context: Context, ready: CompareWidgetState.Ready): String =
    compareDiffPhrase(context, ready, withArrow = false)
