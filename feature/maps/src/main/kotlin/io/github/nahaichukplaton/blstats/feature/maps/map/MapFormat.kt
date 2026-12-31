package io.github.nahaichukplaton.blstats.feature.maps.map

import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.BeatMapDifficulty
import io.github.nahaichukplaton.blstats.feature.maps.component.StandardMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration

/** Длина карты: `2:03`, от часа — `1:02:03`. */
internal fun formatLength(duration: Duration): String = duration.toComponents { hours, minutes, seconds, _ ->
    if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}

/** Дата загрузки в часовом поясе [zone]: `Nov 10, 2025`. */
internal fun formatUploadDate(instant: Instant, locale: Locale, zone: ZoneId): String =
    uploadDateFormatters.getOrPut(locale to zone) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).withZone(zone)
    }.format(instant)

/** `DateTimeFormatter` неизменяем и потокобезопасен, поэтому один на локаль и пояс. */
private val uploadDateFormatters = ConcurrentHashMap<Pair<Locale, ZoneId>, DateTimeFormatter>()

/** Сложности Standard от самой сложной к простой. */
internal fun BeatMap.standardDifficulties(): List<BeatMapDifficulty> =
    difficulties.filter { it.difficulty.mode == StandardMode }.sortedByDescending { it.difficulty.difficulty }

/** Сложности остальных режимов: режимы в порядке карты, внутри каждого — от самой сложной. */
internal fun BeatMap.otherDifficulties(): List<BeatMapDifficulty> =
    difficulties.filter { it.difficulty.mode != StandardMode }
        .groupBy { it.difficulty.mode }
        .values
        .flatMap { mode -> mode.sortedByDescending { it.difficulty.difficulty } }
