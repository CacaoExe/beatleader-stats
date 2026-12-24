package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsPalette

/** Рамка плашки: у вторичных кнопок 1,5 dp, у плашек чуть тоньше. */
private val PlateBorderWidth = 1.dp

/** Прозрачность заливки плашки: сквозь неё виден фон экрана. */
internal const val PlateFillAlpha = 0.2f

/** Рамка плашки; её же берёт разделитель [BlStatsCardAction], чтобы полоса совпадала с рамкой карточки. */
internal fun plateBorderStroke(palette: BlStatsPalette): BorderStroke =
    BorderStroke(PlateBorderWidth, Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd)))

/** Заливка плашки и неоновой плитки: горизонтальный градиент цветов кнопки с альфой [PlateFillAlpha]. */
internal fun plateFillBrush(palette: BlStatsPalette): Brush = Brush.horizontalGradient(
    listOf(
        palette.buttonFillStart.copy(alpha = PlateFillAlpha),
        palette.buttonFillEnd.copy(alpha = PlateFillAlpha),
    ),
)

/**
 * Стиль обычных карточек: полупрозрачная горизонтальная заливка от `buttonFillStart`
 * к `buttonFillEnd` и рамка 1 dp градиентом `accentStart` → `accentEnd`, обрезка по [shape].
 *
 * Модификатор не composable: палитру и форму вызывающий берёт из `BlStatsTheme` сам.
 * Клик (`clickable`, `Card(onClick)`) добавляется после него, чтобы волна ripple шла внутри формы.
 */
fun Modifier.blStatsPlate(palette: BlStatsPalette, shape: Shape): Modifier = this
    .clip(shape)
    .background(plateFillBrush(palette))
    .border(plateBorderStroke(palette), shape)
