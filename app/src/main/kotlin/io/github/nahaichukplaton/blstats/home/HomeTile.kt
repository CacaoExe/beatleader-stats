package io.github.nahaichukplaton.blstats.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.blStatsNeonPlate
import io.github.nahaichukplaton.blstats.core.designsystem.component.pressScale
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme

private val TileGap = 12.dp
private val TileIconSize = 32.dp

/** Квадратная плитка функции на «Главной»: иконка, название и необязательная подпись. */
@Composable
internal fun HomeTile(
    title: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    height: Dp? = null,
) {
    val palette = BlStatsTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .then(if (height != null) Modifier.heightIn(min = height) else Modifier.aspectRatio(1f))
            .pressScale(interactionSource)
            // Свой слой: при нажатии не записывается заново рамка остальных плиток. Свечение выходит за плитку,
            // поэтому слой не обрезает (clip = false по умолчанию).
            .graphicsLayer()
            .blStatsNeonPlate(palette, BlStatsTheme.shapes.tileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(TileIconSize).testTag("tile-icon"),
            colorFilter = ColorFilter.tint(Color.White),
        )
        Text(
            text = title,
            modifier = Modifier.padding(top = 8.dp),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Описание плитки для [HomeTileGrid]. */
internal data class HomeTileItem(
    val title: String,
    @DrawableRes val iconRes: Int,
    val subtitle: String? = null,
    val onClick: () -> Unit,
    /** Широкая плитка занимает ряд целиком и ниже парной. */
    val wide: Boolean = false,
)

/** Минимальные высоты подобраны так, чтобы вся сетка (ряд, ряд, широкая плитка) влезала в телефон без прокрутки. */
private val PairTileHeight = 150.dp
private val WideTileHeight = 120.dp

/** Раскладка по рядам: широкая плитка всегда начинает новый ряд и занимает его целиком. */
internal fun tileRowsOf(tiles: List<HomeTileItem>, columns: Int): List<List<HomeTileItem>> {
    val rows = mutableListOf<List<HomeTileItem>>()
    var current = mutableListOf<HomeTileItem>()
    for (tile in tiles) {
        if (tile.wide) {
            if (current.isNotEmpty()) rows += current
            current = mutableListOf()
            rows += listOf(tile)
        } else {
            current += tile
            if (current.size == columns) {
                rows += current
                current = mutableListOf()
            }
        }
    }
    if (current.isNotEmpty()) rows += current
    return rows
}

private val GridPadding = 16.dp
private val MinTileWidth = 150.dp
private const val MinColumns = 2

/** Число колонок сетки: не меньше двух, плитка не уже ~150dp (в ландшафте их больше, чтобы плитки не росли). */
internal fun tileColumns(availableWidth: Dp): Int {
    val inner = availableWidth - GridPadding * 2
    return maxOf(MinColumns, ((inner + TileGap) / (MinTileWidth + TileGap)).toInt())
}

/**
 * Плитки с минимальной высотой: на крупном шрифте растут, ряд выравнивается по самой высокой.
 * Число колонок зависит от ширины. На маленьком экране, с крупным шрифтом или с [header] сетка прокручивается.
 *
 * @param header блок над плитками: прокручивается вместе с ними.
 */
@Composable
internal fun HomeTileGrid(
    tiles: List<HomeTileItem>,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(modifier = modifier) {
        val columns = tileColumns(maxWidth)
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(GridPadding),
            verticalArrangement = Arrangement.spacedBy(TileGap),
        ) {
            header?.invoke()
            tileRowsOf(tiles, columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(TileGap),
                ) {
                    row.forEach { tile ->
                        HomeTile(
                            title = tile.title,
                            iconRes = tile.iconRes,
                            onClick = tile.onClick,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            subtitle = tile.subtitle,
                            height = if (tile.wide) WideTileHeight else PairTileHeight,
                        )
                    }
                    if (!row.first().wide) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
