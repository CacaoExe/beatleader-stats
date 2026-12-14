package io.github.nahaichukplaton.blstats.core.designsystem.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.nahaichukplaton.blstats.core.designsystem.R

/**
 * Число ошибок словами: «1 miss» / «21 misses», «1 ошибка» / «5 ошибок».
 *
 * Единица — отдельной строкой, чтобы не зависеть от правил множественного числа системы (см. `ds_one_miss`).
 */
@Composable
fun missesText(count: Int): String = if (count == 1) {
    stringResource(R.string.ds_one_miss)
} else {
    pluralStringResource(R.plurals.ds_misses, count, count)
}
