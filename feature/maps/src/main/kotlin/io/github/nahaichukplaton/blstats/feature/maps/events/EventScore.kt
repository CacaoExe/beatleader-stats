package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import io.github.nahaichukplaton.blstats.feature.maps.R
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

private const val MaxFractionDigits = 2

/** Результат в событии с единицей: «7,672.00pp», «124 points», «388 scores». */
@Composable
internal fun eventScoreText(score: Double, unit: EventScoreUnit): String {
    val locale = currentLocale()
    return when (unit) {
        EventScoreUnit.Pp -> stringResource(DsR.string.ds_pp_value, formatDecimal(score, locale))
        EventScoreUnit.Points ->
            countedText(formatShort(score, locale), R.string.event_one_point, R.plurals.event_points)
        EventScoreUnit.Scores -> countedText(
            number = formatDecimal(score, locale, fractionDigits = 0),
            one = R.string.event_one_score,
            many = R.plurals.event_scores,
        )
    }
}

/** Единица (в том числе после округления) — отдельной строкой: форму plurals Android выбирает по языку системы. */
@Composable
private fun countedText(number: String, @StringRes one: Int, @PluralsRes many: Int): String =
    if (number == formatCount(1, currentLocale())) stringResource(one) else pluralStringResource(many, 2, number)

/** Дробная часть без лишних нулей, до двух знаков: `124`, `124.5`, `124.25`. */
internal fun formatShort(value: Double, locale: Locale): String {
    val rounded = BigDecimal.valueOf(value).setScale(MaxFractionDigits, RoundingMode.HALF_EVEN).stripTrailingZeros()
    return formatDecimal(value, locale, fractionDigits = rounded.scale().coerceAtLeast(0))
}
