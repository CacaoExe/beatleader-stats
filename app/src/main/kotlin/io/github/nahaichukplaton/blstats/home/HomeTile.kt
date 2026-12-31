package io.github.nahaichukplaton.blstats.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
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

/** Минимальные высоты подобраны так, чтобы два ряда и широкая плитка влезали в телефон без прокрутки. */
private val PairTileHeight = 150.dp
private val WideTileHeight = 136.dp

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

/** Закреплённая плитка занимает не больше этой доли высоты экрана, иначе она стоит последней в списке. */
private const val PinnedMaxFraction = 1f / 3f

/** Высота полосы, на которой список растворяется над закреплённой плиткой. */
private val FadeHeight = 48.dp

/**
 * Плитки с минимальной высотой: на крупном шрифте растут, ряд выравнивается по самой высокой.
 * Число колонок зависит от ширины. На маленьком экране, с крупным шрифтом или с [header] сетка прокручивается.
 *
 * @param pinned широкая плитка внизу экрана, которая не прокручивается. Если экран для неё низкий
 * (больше [PinnedMaxFraction] высоты), она стоит последней в списке.
 * @param header блок над плитками: прокручивается вместе с ними.
 */
@Composable
internal fun HomeTileGrid(
    tiles: List<HomeTileItem>,
    modifier: Modifier = Modifier,
    pinned: HomeTileItem? = null,
    header: (@Composable () -> Unit)? = null,
) {
    val scrollState = rememberScrollState()
    // Ширина плитки в списке и внизу экрана одна, поэтому и высота одна: решение не скачет туда-обратно.
    var pinnedHeight by remember { mutableStateOf(WideTileHeight) }
    val density = LocalDensity.current
    val measurePinned = Modifier.onSizeChanged { pinnedHeight = with(density) { it.height.toDp() } }

    BoxWithConstraints(modifier = modifier) {
        val columns = tileColumns(maxWidth)
        val bottomTile = pinned?.takeIf { pinnedHeight <= maxHeight * PinnedMaxFraction }
        val scrolled = if (bottomTile == null) tiles + listOfNotNull(pinned) else tiles
        // Группа целиком: порядок «плитки, потом закреплённая» не выходит за пределы «Главной».
        Column(modifier = Modifier.semantics { isTraversalGroup = true }) {
            Column(
                modifier = Modifier
                    .then(if (bottomTile != null) Modifier.weight(1f).fadeAtBottom(scrollState) else Modifier)
                    .semantics { isTraversalGroup = true }
                    .verticalScroll(scrollState)
                    .padding(horizontal = GridPadding)
                    // До закреплённой плитки обычный промежуток, а не отступ от края экрана.
                    .padding(top = GridPadding, bottom = if (bottomTile != null) TileGap else GridPadding),
                verticalArrangement = Arrangement.spacedBy(TileGap),
            ) {
                header?.invoke()
                tileRowsOf(scrolled, columns).forEach { row ->
                    TileRow(row, columns, tileModifier = if (row.first() === pinned) measurePinned else Modifier)
                }
            }
            if (bottomTile != null) PinnedTile(bottomTile, scrollState, tileModifier = measurePinned)
        }
    }
}

@Composable
private fun TileRow(row: List<HomeTileItem>, columns: Int, tileModifier: Modifier) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(TileGap),
    ) {
        row.forEach { tile ->
            HomeTile(tile, tileModifier.weight(1f).fillMaxHeight())
        }
        if (!row.first().wide) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun PinnedTile(tile: HomeTileItem, scrollState: ScrollState, tileModifier: Modifier) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                isTraversalGroup = true
                traversalIndex = 1f
            }
            // Палец чаще всего внизу экрана: список листается и свайпом, начатым на закреплённой плитке.
            .scrollable(scrollState, Orientation.Vertical, reverseDirection = true)
            .padding(start = GridPadding, end = GridPadding, bottom = GridPadding),
    ) {
        HomeTile(tile, tileModifier.fillMaxWidth())
    }
}

@Composable
private fun HomeTile(tile: HomeTileItem, modifier: Modifier) {
    HomeTile(
        title = tile.title,
        iconRes = tile.iconRes,
        onClick = tile.onClick,
        modifier = modifier,
        subtitle = tile.subtitle,
        height = if (tile.wide) WideTileHeight else PairTileHeight,
    )
}

/**
 * Растворяет нижний край списка через прозрачность: фон у тем градиентный, полоса цвета была бы видна.
 * Полоса не выше остатка прокрутки, поэтому в конце списка и без прокрутки плитки не бледнеют.
 */
private fun Modifier.fadeAtBottom(scrollState: ScrollState): Modifier = this
    .graphicsLayer {
        // Маске нужен отдельный буфер, без прокрутки он не тратится.
        compositingStrategy =
            if (scrollState.canScrollForward) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        val fade = minOf(FadeHeight.toPx(), (scrollState.maxValue - scrollState.value).toFloat())
        if (fade > 0f) {
            val mask = Brush.verticalGradient(
                colors = listOf(Color.Black, Color.Transparent),
                startY = size.height - fade,
                endY = size.height,
            )
            drawRect(brush = mask, blendMode = BlendMode.DstIn)
        }
    }
