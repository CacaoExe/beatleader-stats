package io.github.nahaichukplaton.blstats.feature.scores.details

import android.content.res.Resources
import io.github.nahaichukplaton.blstats.core.designsystem.component.labelRes
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.feature.scores.R
import java.util.Locale
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * Начало ссылки на реплей скора. Такая же константа лежит в `:feature:highlights` (там она приватная):
 * зависеть от модуля хайлайтов ради одной строки не нужно.
 */
internal const val ReplayScoreUrl = "https://replay.beatleader.com/?scoreId="

private const val StatsSeparator = " · "

/**
 * Текст для «Поделиться»: игрок, песня, сложность, точность, PP и место, ссылка на реплей (если он есть).
 * Текст уходит другим людям, поэтому числа форматируются локалью приложения (`ds_format_locale`), а не телефона.
 *
 * PP не пишем у нерейтинговых скоров (он равен нулю), место — если оно неизвестно (`rank <= 0`),
 * имя игрока — если оно ещё не загружено.
 */
fun scoreShareText(resources: Resources, score: Score, playerName: String?): String {
    val locale = Locale.forLanguageTag(resources.getString(DsR.string.ds_format_locale))
    val difficulty = resources.getString(score.difficulty.difficulty.labelRes())
    val title = playerName?.trim()?.takeIf { it.isNotEmpty() }
        ?.let { resources.getString(R.string.share_title_with_player, it, score.map.name, difficulty) }
        ?: resources.getString(R.string.share_title, score.map.name, difficulty)
    val stats = buildList {
        add(formatAccuracy(score.accuracy, locale))
        if (score.pp > 0) add(resources.getString(DsR.string.ds_pp_value, formatDecimal(score.pp, locale)))
        if (score.rank > 0) add(resources.getString(R.string.score_rank_value, formatCount(score.rank, locale)))
    }
    val lines = buildList {
        add(title)
        add(stats.joinToString(StatsSeparator))
        if (score.hasReplay) add(ReplayScoreUrl + score.id)
    }
    return lines.joinToString("\n")
}
