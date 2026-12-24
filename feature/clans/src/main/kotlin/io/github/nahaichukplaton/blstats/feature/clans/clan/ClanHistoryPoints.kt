package io.github.nahaichukplaton.blstats.feature.clans.clan

import io.github.nahaichukplaton.blstats.core.model.ClanHistoryPoint
import java.time.Duration
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** Минимум точек, с которого график имеет смысл. */
internal const val MinHistoryPoints = 2

private const val MinutesInDay = 24 * 60.0
private const val HalfDayHours = 12L

/** Точка на графике: [day] — сколько суток прошло с первой точки, пропущенные дни дают разрыв в номерах. */
internal data class ClanChartPoint(val day: Int, val point: ClanHistoryPoint)

/**
 * Точки по дням. Сервер пишет их раз в сутки около полуночи с разбросом в минуты, поэтому дни считаются округлением
 * времени от первой точки, а не по календарю. Если на один день пришлось две точки, остаётся последняя.
 */
internal fun List<ClanHistoryPoint>.chartPoints(): List<ClanChartPoint> {
    val first = firstOrNull()?.timestamp ?: return emptyList()
    return associateBy { (Duration.between(first, it.timestamp).toMinutes() / MinutesInDay).roundToInt() }
        .toSortedMap()
        .map { (day, point) -> ClanChartPoint(day, point) }
}

/** `DateTimeFormatter` неизменяем, один на все графики. */
private val ChartDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM")

/** Дата на оси X. Отсчёт идёт от ближайшей к первой точке полуночи: запись в 23:58 относится уже к новому дню. */
internal fun List<ClanChartPoint>.dateLabel(day: Int): String =
    first().point.timestamp.atOffset(ZoneOffset.UTC).plusHours(HalfDayHours).toLocalDate()
        .plusDays(day.toLong())
        .format(ChartDateFormatter)

internal fun ClanHistoryPoint.chartValue(mode: ClanHistoryMode): Double = when (mode) {
    ClanHistoryMode.Captured -> capturedMapsCount.toDouble()
    ClanHistoryMode.Pp -> pp
}

/** Ось Y: границы кратны [step]. */
internal data class ClanChartAxis(val min: Double, val max: Double, val step: Double)

/** Делений на оси не больше стольки, не считая округления границ. */
private const val TargetTicks = 5
private const val Decade = 10.0
private const val Epsilon = 1e-9
private val StepMultipliers = listOf(1.0, 2.0, 5.0, Decade)

/**
 * Ось с круглыми подписями вокруг значений от [min] до [max]. Подписи целые, поэтому шаг не меньше единицы, иначе
 * соседние совпали бы. Ровная линия идёт посередине, а не по краю. Отрицательных значений у клана нет.
 */
internal fun chartAxis(min: Double, max: Double): ClanChartAxis {
    val step = axisStep(max - min)
    var low = floor(min / step + Epsilon) * step
    var high = ceil(max / step - Epsilon) * step
    if (high <= low) {
        low = (low - step).coerceAtLeast(0.0)
        high += step
    }
    return ClanChartAxis(min = low, max = high, step = step)
}

/** Шаг 1, 2 или 5 x 10^k. */
private fun axisStep(range: Double): Double {
    val raw = range / TargetTicks
    if (raw <= 1.0) return 1.0
    val magnitude = Decade.pow(floor(log10(raw)))
    return StepMultipliers.first { it * magnitude >= raw - Epsilon } * magnitude
}
