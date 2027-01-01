package io.github.nahaichukplaton.blstats.feature.maps.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.Shimmer
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox

/**
 * Заглушка размером с [content]: он измеряется, но не виден, не нажимается и не читается TalkBack. Так высота совпадает
 * с настоящей при любом размере шрифта, и после загрузки блоки ниже остаются на месте.
 *
 * @param inset на сколько блик ниже [content] сверху и снизу: у строк текста это просвет между ними.
 * @param shape обрезает блик, если форма настоящего блока отличается от обычной заглушки.
 */
@Composable
internal fun SizedPlaceholder(
    shimmer: Shimmer,
    modifier: Modifier = Modifier,
    inset: Dp = 0.dp,
    shape: Shape = RectangleShape,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        Box(modifier = Modifier.alpha(0f).clearAndSetSemantics {}.focusProperties { canFocus = false }) { content() }
        // Пустой `pointerInput` закрывает [content] от нажатий, а прокрутку списка под пальцем не съедает.
        ShimmerBox(
            modifier = Modifier.matchParentSize().pointerInput(Unit) {}.padding(vertical = inset).clip(shape),
            shimmer = shimmer,
        )
    }
}
