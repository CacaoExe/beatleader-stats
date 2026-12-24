package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.Shimmer
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox

private const val NameWidthFraction = 0.7f
private const val ValuesWidthFraction = 0.5f

/**
 * Заглушка [ClanRankingRow]: та же раскладка и высота, что у клана с названием в одну строку, поэтому после загрузки
 * список не сдвигается.
 *
 * @param numberWidth как у [ClanRankingRow]: `null` — номеров в этом списке не будет.
 */
@Composable
internal fun ClanRowSkeleton(numberWidth: Dp?, shimmer: Shimmer) {
    BlStatsCard(glow = true) {
        ClanRowLayout(
            numberWidth = numberWidth,
            number = { ShimmerBox(modifier = Modifier.size(width = 20.dp, height = 14.dp), shimmer = shimmer) },
            icon = { ShimmerBox(modifier = Modifier.size(ClanRowIconSize), shimmer = shimmer) },
        ) {
            LineSkeleton(clanNameStyle(), NameWidthFraction, height = 14.dp, shimmer = shimmer)
            LineSkeleton(clanValueStyle(), ValuesWidthFraction, height = 12.dp, shimmer = shimmer)
        }
    }
}

/** Плашка [height] в строке, высота которой равна строке текста стилем [style]. */
@Composable
private fun LineSkeleton(style: TextStyle, widthFraction: Float, height: Dp, shimmer: Shimmer) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val lineHeight = remember(measurer, style, density) {
        with(density) { measurer.measure("0", style).size.height.toDp() }
    }
    Box(modifier = Modifier.fillMaxWidth().height(lineHeight), contentAlignment = Alignment.CenterStart) {
        ShimmerBox(modifier = Modifier.fillMaxWidth(widthFraction).height(height), shimmer = shimmer)
    }
}
