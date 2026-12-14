package io.github.nahaichukplaton.blstats.core.designsystem.format

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import io.github.nahaichukplaton.blstats.core.designsystem.R
import java.util.Locale

/**
 * Локаль для форматирования чисел и дат: язык, на котором показан интерфейс.
 * Берётся из строкового ресурса, чтобы язык без перевода (например, украинский)
 * форматировался как английский текст рядом.
 */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = Locale.forLanguageTag(stringResource(R.string.ds_format_locale))
