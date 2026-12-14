package io.github.nahaichukplaton.blstats.feature.clans

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount

/**
 * «1 player» / «142 players». Единица — отдельной строкой, чтобы не зависеть от правил множественного числа
 * системы.
 */
@Composable
internal fun playersText(count: Int): String = if (count == 1) {
    stringResource(R.string.clan_one_player)
} else {
    pluralStringResource(R.plurals.clan_players, count, formatCount(count, currentLocale()))
}

/** «1 map» / «321 maps»; см. [playersText]. */
@Composable
internal fun mapsText(count: Int): String = if (count == 1) {
    stringResource(R.string.clan_one_map)
} else {
    pluralStringResource(R.plurals.clan_maps, count, formatCount(count, currentLocale()))
}
