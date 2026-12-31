package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatMonthDay
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.map.formatUploadDate
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** «Ends Jan 5», пока событие идёт, и «Ended Nov 7», когда закончилось. */
@Composable
internal fun eventDateText(endsAt: Instant, now: Instant): String = stringResource(
    if (hasEnded(endsAt, now)) R.string.events_ended else R.string.events_ends,
    formatEventDate(endsAt, now, currentLocale(), ZoneId.systemDefault()),
)

internal fun hasEnded(endsAt: Instant, now: Instant): Boolean = !now.isBefore(endsAt)

/** `Nov 7`, а если год не текущий — `Nov 7, 2025`. */
internal fun formatEventDate(date: Instant, now: Instant, locale: Locale, zone: ZoneId): String {
    val day = date.atZone(zone).toLocalDate()
    val isThisYear = day.year == now.atZone(zone).year
    return if (isThisYear) formatMonthDay(day, locale) else formatUploadDate(date, locale, zone)
}
