package io.github.nahaichukplaton.blstats.feature.compare

import io.github.nahaichukplaton.blstats.core.model.ComparisonSide
import io.github.nahaichukplaton.blstats.core.model.Score
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Строки окна сравнения уровня, в порядке показа.
 *
 * @property metric число, по которому выбирают лучшего; `null` — строку не подсвечиваем (модификаторы, дата).
 * @property lowerIsBetter чем меньше число, тем лучше (место, ошибки, паузы).
 */
internal enum class MapStatRow(
    val metric: ((Score) -> Double?)?,
    val lowerIsBetter: Boolean = false,
) {
    Accuracy({ it.accuracy }),

    /** У нерейтинговой карты PP равен нулю: числа нет, сравнивать нечего. */
    Pp({ score -> score.pp.takeIf { it > 0 } }),
    Rank({ it.rank.toDouble() }, lowerIsBetter = true),
    Score({ it.modifiedScore.toDouble() }),
    MaxCombo({ it.maxCombo.toDouble() }),
    MissedNotes({ it.missedNotes.toDouble() }, lowerIsBetter = true),
    BadCuts({ it.badCuts.toDouble() }, lowerIsBetter = true),
    BombsHit({ it.bombCuts.toDouble() }, lowerIsBetter = true),
    WallsHit({ it.wallsHit.toDouble() }, lowerIsBetter = true),
    Pauses({ it.pauses.toDouble() }, lowerIsBetter = true),

    /** Фулл-комбо лучше, чем его отсутствие. */
    FullCombo({ if (it.fullCombo) 1.0 else 0.0 }),
    Modifiers(null),
    Date(null),
}

/**
 * Чей результат в строке лучше; `null` при равенстве, если строку не подсвечиваем или если одна из сторон
 * карту не играла.
 */
internal fun MapStatRow.betterSide(a: Score?, b: Score?): ComparisonSide? {
    val metric = metric
    return when {
        metric == null || a == null || b == null -> null
        // Место 0 — неизвестное, а не первое.
        this == MapStatRow.Rank -> betterRankSide(a.rank, b.rank)
        else -> betterSide(metric(a), metric(b), lowerIsBetter)
    }
}

/** Строки окна: строка PP только если PP есть хотя бы у одной из сторон. */
internal fun visibleStatRows(a: Score?, b: Score?): List<MapStatRow> {
    val hasPp = listOfNotNull(a, b).any { it.pp > 0 }
    return MapStatRow.entries.filter { it != MapStatRow.Pp || hasPp }
}

/** Дата скора без времени, в формате локали приложения: `Nov 28, 2026`. */
internal fun formatStatDate(instant: Instant, locale: Locale, zone: ZoneId): String =
    statDateFormatters.getOrPut(locale to zone) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).withZone(zone)
    }.format(instant)

/** `DateTimeFormatter` неизменяем и потокобезопасен, поэтому один на локаль и пояс. */
private val statDateFormatters = ConcurrentHashMap<Pair<Locale, ZoneId>, DateTimeFormatter>()
