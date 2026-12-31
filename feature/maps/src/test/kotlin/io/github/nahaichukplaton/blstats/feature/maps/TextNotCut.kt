package io.github.nahaichukplaton.blstats.feature.maps

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * Прокручивает к [text], проверяет, что он виден целиком и без многоточия, и отдаёт его раскладку.
 * Нужен `@GraphicsMode(NATIVE)`.
 */
internal fun ComposeContentTestRule.assertNotCut(text: String): TextLayoutResult {
    val node = onNodeWithText(text, useUnmergedTree = true).performScrollTo()
    node.assertIsDisplayed()
    val layouts = mutableListOf<TextLayoutResult>()
    val semantics = node.fetchSemanticsNode()
    semantics.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
    val layout = layouts.single()
    assertFalse("'$text' has more lines than allowed", layout.multiParagraph.didExceedMaxLines)
    assertFalse("'$text' ends with an ellipsis", layout.isLineEllipsized(layout.lineCount - 1))
    val widest = (0 until layout.lineCount).maxOf { layout.getLineRight(it) - layout.getLineLeft(it) }
    assertTrue("'$text' is wider than its node: $widest", widest <= semantics.size.width + 1f)
    assertTrue("'$text' is cut", semantics.size.height >= layout.multiParagraph.height.toInt())
    // Обрезка родителями: видимая часть узла не меньше самого узла.
    assertEquals("'$text' is clipped", semantics.size.height.toFloat(), semantics.boundsInRoot.height, 1f)
    return layout
}
