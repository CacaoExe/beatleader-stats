package io.github.nahaichukplaton.blstats.feature.maps

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** Ждёт, пока на экране появится [text], в том числе как часть более длинного. */
internal fun ComposeContentTestRule.waitForText(text: String) = waitUntil(timeoutMillis = 10_000) {
    onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
}

/** Раскладка текста [text]. Нужен `@GraphicsMode(NATIVE)`. */
internal fun ComposeContentTestRule.layoutOf(text: String): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithText(text, useUnmergedTree = true)
        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
    return layouts.single()
}

/**
 * Прокручивает к [text], проверяет, что он виден целиком и без многоточия, и отдаёт его раскладку.
 * Нужен `@GraphicsMode(NATIVE)`.
 */
internal fun ComposeContentTestRule.assertNotCut(text: String): TextLayoutResult {
    val node = onNodeWithText(text, useUnmergedTree = true).performScrollTo()
    node.assertIsDisplayed()
    val semantics = node.fetchSemanticsNode()
    val layout = layoutOf(text)
    assertFalse("'$text' has more lines than allowed", layout.multiParagraph.didExceedMaxLines)
    assertFalse("'$text' ends with an ellipsis", layout.isLineEllipsized(layout.lineCount - 1))
    val widest = (0 until layout.lineCount).maxOf { layout.getLineRight(it) - layout.getLineLeft(it) }
    assertTrue("'$text' is wider than its node: $widest", widest <= semantics.size.width + 1f)
    assertTrue("'$text' is cut", semantics.size.height >= layout.multiParagraph.height.toInt())
    // Обрезка родителями: видимая часть узла не меньше самого узла.
    assertEquals("'$text' is clipped", semantics.size.height.toFloat(), semantics.boundsInRoot.height, 1f)
    return layout
}
