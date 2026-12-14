package io.github.nahaichukplaton.blstats.core.designsystem.format

import java.text.NumberFormat
import java.util.Locale

private const val DefaultFractionDigits = 2

private enum class Kind { Percent, Number, Integer }

private data class FormatKey(val kind: Kind, val locale: Locale)

/**
 * `NumberFormat` дорого создавать (разбор шаблона локали), но он не потокобезопасен, поэтому общий кэш на весь процесс
 * не годится: форматировать могут и главный поток, и фоновые. Кэш лежит в `ThreadLocal`: у каждого потока свои
 * экземпляры, блокировок нет, а повторный вызов в том же потоке переиспользует форматтер. Знаки после запятой
 * выставляются перед каждым форматированием, так что общий экземпляр не «помнит» чужие настройки.
 */
private val formats = object : ThreadLocal<HashMap<FormatKey, NumberFormat>>() {
    override fun initialValue(): HashMap<FormatKey, NumberFormat> = HashMap()
}

private fun cached(kind: Kind, locale: Locale): NumberFormat =
    checkNotNull(formats.get()).getOrPut(FormatKey(kind, locale)) {
        when (kind) {
            Kind.Percent -> NumberFormat.getPercentInstance(locale)
            Kind.Number -> NumberFormat.getNumberInstance(locale)
            Kind.Integer -> NumberFormat.getIntegerInstance(locale)
        }
    }

/** Точность из доли (0–1) в проценты с двумя знаками: `0.9642` → `96.42%`. */
fun formatAccuracy(fraction: Double, locale: Locale): String =
    cached(Kind.Percent, locale).apply {
        minimumFractionDigits = DefaultFractionDigits
        maximumFractionDigits = DefaultFractionDigits
    }.format(fraction)

/** Дробное число (PP, звёзды) с фиксированным числом знаков после запятой. */
fun formatDecimal(value: Double, locale: Locale, fractionDigits: Int = DefaultFractionDigits): String =
    cached(Kind.Number, locale).apply {
        minimumFractionDigits = fractionDigits
        maximumFractionDigits = fractionDigits
    }.format(value)

/** Целое число (ранг, количество игр) с разделителями тысяч. */
fun formatCount(value: Int, locale: Locale): String = cached(Kind.Integer, locale).format(value)
