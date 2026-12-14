package io.github.nahaichukplaton.blstats.feature.scores.format

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Дата и время скора в часовом поясе [zone], в формате локали: `1 нояб. 2026 г., 14:05`. */
internal fun formatScoreDate(instant: Instant, locale: Locale, zone: ZoneId): String =
    scoreDateFormatters.getOrPut(locale to zone) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)
            .withZone(zone)
    }.format(instant)

/** `DateTimeFormatter` неизменяем и потокобезопасен, поэтому один на локаль и пояс. */
private val scoreDateFormatters = ConcurrentHashMap<Pair<Locale, ZoneId>, DateTimeFormatter>()
