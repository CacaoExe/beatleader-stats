package io.github.nahaichukplaton.blstats.core.designsystem.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.nahaichukplaton.blstats.core.designsystem.R
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private const val MinutesInHour = 60
private const val HoursInDay = 24
private const val DaysInWeek = 7

/** Насколько давно что-то произошло, в самых крупных единицах. */
sealed interface RelativeAge {
    /** Меньше минуты назад (или время из будущего из-за расхождения часов). */
    data object JustNow : RelativeAge

    data class Minutes(val count: Int) : RelativeAge

    data class Hours(val count: Int) : RelativeAge

    data class Days(val count: Int) : RelativeAge

    /** Неделя и больше: показываем дату. */
    data object Older : RelativeAge
}

/** Возраст момента [then] на момент [now]. */
fun relativeAge(then: Instant, now: Instant): RelativeAge {
    val elapsed = Duration.between(then, now)
    return when {
        elapsed.toMinutes() < 1 -> RelativeAge.JustNow
        elapsed.toMinutes() < MinutesInHour -> RelativeAge.Minutes(elapsed.toMinutes().toInt())
        elapsed.toHours() < HoursInDay -> RelativeAge.Hours(elapsed.toHours().toInt())
        elapsed.toDays() < DaysInWeek -> RelativeAge.Days(elapsed.toDays().toInt())
        else -> RelativeAge.Older
    }
}

/** Дата без времени в часовом поясе [zone], в формате локали: `1 нояб. 2026 г.`. */
internal fun formatShortDate(instant: Instant, locale: Locale, zone: ZoneId): String =
    shortDateFormatters.getOrPut(locale to zone) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).withZone(zone)
    }.format(instant)

/** `DateTimeFormatter` неизменяем и потокобезопасен, поэтому один на локаль и пояс. */
private val shortDateFormatters = ConcurrentHashMap<Pair<Locale, ZoneId>, DateTimeFormatter>()

/** Месяц и день для подписей под графиками: `Nov 7`. Порядок английский: интерфейс только на английском. */
fun formatMonthDay(date: LocalDate, locale: Locale): String =
    monthDayFormatters.getOrPut(locale) { DateTimeFormatter.ofPattern("MMM d", locale) }.format(date)

private val monthDayFormatters = ConcurrentHashMap<Locale, DateTimeFormatter>()

/**
 * Давность скора коротко: «только что», «5m ago» / «5 мин назад», «3h ago» / «3 ч назад», «2d ago» / «2 дн. назад»;
 * старше недели — дата. Единицы без множественного числа, поэтому plurals не нужны.
 */
@Composable
fun relativeTimeText(then: Instant, now: Instant): String {
    val locale = currentLocale()
    return when (val age = relativeAge(then, now)) {
        RelativeAge.JustNow -> stringResource(R.string.ds_time_just_now)
        is RelativeAge.Minutes -> stringResource(R.string.ds_time_minutes_ago, age.count)
        is RelativeAge.Hours -> stringResource(R.string.ds_time_hours_ago, age.count)
        is RelativeAge.Days -> stringResource(R.string.ds_time_days_ago, age.count)
        RelativeAge.Older -> formatShortDate(then, locale, ZoneId.systemDefault())
    }
}
