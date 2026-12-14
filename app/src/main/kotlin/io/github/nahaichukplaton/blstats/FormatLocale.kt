package io.github.nahaichukplaton.blstats

import android.content.Context
import java.util.Locale
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * Локаль для чисел и дат вне Compose (виджет, уведомления): та же, что у экранов приложения
 * (`currentLocale()` в дизайн-системе). Приложение только на английском, поэтому «9,031.05», а не «9 031,05»
 * на телефоне с украинской локалью.
 */
internal fun Context.formatLocale(): Locale = Locale.forLanguageTag(getString(DsR.string.ds_format_locale))
