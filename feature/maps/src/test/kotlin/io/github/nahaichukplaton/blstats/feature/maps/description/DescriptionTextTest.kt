package io.github.nahaichukplaton.blstats.feature.maps.description

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.feature.maps.layoutOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp")
class DescriptionTextTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val opened = mutableListOf<String>()

    private fun show(text: String) {
        composeRule.setContent {
            BlStatsTheme {
                Box(Modifier.padding(horizontal = 16.dp)) { DescriptionText(text, onOpenLink = { opened += it }) }
            }
        }
    }

    private fun toggle(label: String) = composeRule.onNodeWithText(label).performClick()

    private fun linksOf(text: String): List<String> {
        val shown = composeRule.onNodeWithText(text).fetchSemanticsNode().config[SemanticsProperties.Text].single()
        return shown.getLinkAnnotations(0, shown.length).map { (it.item as LinkAnnotation.Clickable).tag }
    }

    @Test
    fun `long description collapses and expands`() {
        val text = (1..12).joinToString("\n") { "Line $it" }
        show(text)

        assertEquals(6, composeRule.layoutOf(text).lineCount)
        toggle("Show more")
        assertEquals(12, composeRule.layoutOf(text).lineCount)
        toggle("Show less")
        assertEquals(6, composeRule.layoutOf(text).lineCount)
        composeRule.onNodeWithText("Show more").assertExists()
    }

    @Test
    fun `description that fits has no button`() {
        show((1..6).joinToString("\n") { "Line $it" })

        composeRule.onNodeWithText("Show more").assertDoesNotExist()
        composeRule.onNodeWithText("Show less").assertDoesNotExist()
    }

    @Test
    fun `collapsed text does not end with empty lines`() {
        val text = "One\nTwo\nThree\nFour\n\n\nFive\nSix\nSeven"
        show(text)

        val layout = composeRule.layoutOf(text)

        assertEquals(4, layout.lineCount)
        assertTrue("no ellipsis after the last text", layout.isLineEllipsized(3))
        toggle("Show more")
        assertEquals(9, composeRule.layoutOf(text).lineCount)
    }

    @Test
    fun `a link cut by the collapsed description opens only after show more`() {
        val visible = "https://x.y/a"
        // Шестая строка кончается посреди этого адреса.
        val cut = "https://discord.gg.join-our-pack-and-play-with-us.every-day.example.evil.com/abc"
        val text = "Line 1 $visible\nLine 2\nLine 3\nLine 4\nLine 5\n$cut\nLine 7"
        show(text)

        assertEquals(listOf(visible), linksOf(text))
        toggle("Show more")
        assertEquals(listOf(visible, cut), linksOf(text))
        toggle("Show less")
        assertEquals(listOf(visible), linksOf(text))
    }

    @Test
    fun `links below the collapsed description are clickable only after show more`() {
        val urls = (1..12).map { "https://x.y/$it" }
        val text = urls.mapIndexed { index, url -> "Line ${index + 1} $url" }.joinToString("\n")
        show(text)

        val collapsed = linksOf(text)
        assertEquals(urls.take(5), collapsed.take(5))
        // Закрывает ли многоточие шестую, зависит от ширины; ниже неё ссылок быть не должно.
        assertTrue(collapsed.toString(), collapsed.size <= 6)
        toggle("Show more")
        assertEquals(urls, linksOf(text))
    }

    @Test
    fun `a link that was below the collapsed part opens its address`() {
        val text = (1..40).joinToString("\n") { "Line $it" } + "\nhttps://example.com/rules"
        show(text)
        assertEquals(emptyList<String>(), linksOf(text))

        toggle("Show more")
        composeRule.onNodeWithText(text).performFirstLinkClick()

        assertEquals(listOf("https://example.com/rules"), opened)
    }
}
