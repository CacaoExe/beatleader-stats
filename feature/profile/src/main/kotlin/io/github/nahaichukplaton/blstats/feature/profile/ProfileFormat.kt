package io.github.nahaichukplaton.blstats.feature.profile

import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Направление изменения показателя за неделю. */
enum class Trend { Up, Down, Flat }

/** Изменение показателя: готовый текст со знаком и направление для цвета. */
data class Change(val text: String, val trend: Trend)

/** Форматирование чисел профиля. Вынесено из Composable, чтобы покрыть тестами. */
internal object ProfileFormat {
    private const val MINUS = "−"
    private const val UNKNOWN_RANK = "#—"
    private const val PP_SCALE = 100.0

    fun rank(value: Int, locale: Locale): String = "#" + formatCount(value, locale)

    /** Место игрока. У игроков без PP сервер отдаёт 0: вместо него тире. Для оси графика — [rank]. */
    fun playerRank(value: Int, locale: Locale): String = if (value > 0) rank(value, locale) else UNKNOWN_RANK

    /** Изменение ранга за неделю: «плюс» — поднялся. `null`, если ранга неделю назад нет. */
    fun rankChange(current: Int, lastWeek: Int, locale: Locale): Change? {
        if (lastWeek <= 0 || current <= 0) return null
        val gained = lastWeek - current
        return Change(signed(formatCount(abs(gained), locale), gained.toLong()), trend(gained.toLong()))
    }

    /** Изменение PP за неделю, с округлением до сотых. */
    fun ppChange(current: Double, lastWeek: Double, locale: Locale): Change {
        val hundredths = ((current - lastWeek) * PP_SCALE).roundToLong()
        return Change(signed(formatDecimal(abs(hundredths) / PP_SCALE, locale), hundredths), trend(hundredths))
    }

    private fun signed(absolute: String, sign: Long): String = when {
        sign > 0 -> "+$absolute"
        sign < 0 -> MINUS + absolute
        else -> absolute
    }

    private fun trend(sign: Long): Trend = when {
        sign > 0 -> Trend.Up
        sign < 0 -> Trend.Down
        else -> Trend.Flat
    }
}
