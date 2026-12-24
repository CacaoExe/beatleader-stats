package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val ClanRowIconSize = 48.dp

/** С этого масштаба шрифта номер стоит над названием: в своём столбце он не оставил бы места значениям. */
private const val StackedNumberFontScale = 1.5f

/** Раскладка строки рейтинга, общая для клана и его заглушки: столбец номера, значок и строки текста [lines]. */
@Composable
internal fun ClanRowLayout(
    numberWidth: Dp?,
    number: @Composable () -> Unit,
    icon: @Composable () -> Unit,
    lines: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (numberWidth != null && !isNumberStacked()) {
            Box(modifier = Modifier.widthIn(min = numberWidth)) { number() }
        }
        icon()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = lines,
        )
    }
}

@Composable
internal fun isNumberStacked(): Boolean = LocalDensity.current.fontScale >= StackedNumberFontScale
