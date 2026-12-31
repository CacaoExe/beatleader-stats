package io.github.nahaichukplaton.blstats.feature.maps.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.nahaichukplaton.blstats.core.designsystem.component.blStatsNeonPlate
import io.github.nahaichukplaton.blstats.core.designsystem.component.pressScale
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme

/** Тег обложек карточки. */
internal const val CoversTag = "maps-covers"

private val CardMinHeight = 150.dp
private val TileMinHeight = 92.dp
private val TileIconSize = 28.dp

/** Какую часть ширины карточки занимают обложки и какую — текст. */
private const val CoversFraction = 0.75f
private const val TextFraction = 0.5f

/** Под текстом обложки почти прозрачны, к правому краю проявляются целиком. */
private const val CoverAlphaUnderText = 0.25f
private const val FadeEnd = 0.4f
private const val SolidStart = 0.6f

/** С этого масштаба шрифта текст занимает всю карточку, и обложки приглушены целиком. */
private const val WideTextFontScale = 1.5f

/** Плитка с неоновой рамкой «Главной»: нажатие, просадка и форма темы. */
@Composable
private fun NeonTile(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(interactionSource)
            // Свой слой: при нажатии не записывается заново рамка остальных плиток.
            .graphicsLayer()
            .blStatsNeonPlate(BlStatsTheme.palette, BlStatsTheme.shapes.tileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) { content() }
}

/**
 * Большая карточка раздела: слева название и подпись, справа обложки.
 *
 * @param covers ссылки на обложки; пустой список — карточка без них.
 */
@Composable
internal fun CoversCard(
    title: String,
    description: String,
    covers: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val wideText = LocalDensity.current.fontScale >= WideTextFontScale
    NeonTile(onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = CardMinHeight)) {
        Box(contentAlignment = Alignment.CenterStart) {
            if (covers.isNotEmpty()) {
                Row(modifier = Modifier.matchParentSize()) {
                    Spacer(Modifier.weight(1f - CoversFraction))
                    Covers(covers, muted = wideText, modifier = Modifier.weight(CoversFraction).fillMaxHeight())
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (wideText) 1f else TextFraction)
                    .padding(start = 24.dp, end = if (wideText) 24.dp else 0.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                )
                Text(text = description, color = Color.White, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Covers(covers: List<String>, muted: Boolean, modifier: Modifier) {
    val mask = remember(muted) {
        val under = Color.Black.copy(alpha = CoverAlphaUnderText)
        Brush.horizontalGradient(
            0f to Color.Transparent,
            FadeEnd to under,
            SolidStart to if (muted) under else Color.Black,
            1f to if (muted) under else Color.Black,
        )
    }
    Row(
        modifier = modifier
            .testTag(CoversTag)
            // Прозрачность, а не полоса цвета: фон у тем разный. Маске нужен отдельный буфер.
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(brush = mask, blendMode = BlendMode.DstIn)
            },
    ) {
        covers.forEach { url ->
            // Обложка только украшает карточку: TalkBack её пропускает, а без сети место остаётся пустым.
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** Небольшая плитка: значок и название. */
@Composable
internal fun MapsTile(
    @StringRes title: Int,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NeonTile(onClick = onClick, modifier = modifier.heightIn(min = TileMinHeight)) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(TileIconSize),
                tint = Color.White,
            )
            Text(
                text = stringResource(title),
                modifier = Modifier.padding(top = 6.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
            )
        }
    }
}
