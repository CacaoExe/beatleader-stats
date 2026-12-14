package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ComparisonResult
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.PlayerStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Тесты меряют положение и ширину текста: без нативной графики Robolectric меряет текст фиктивно.
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w480dp-h900dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WinsCardSkillsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun player(id: String, acc: Double, tech: Double, pass: Double) = Player(
        id = id,
        name = "Name $id",
        avatarUrl = null,
        country = "UA",
        pp = 100.0,
        rank = 10,
        countryRank = 1,
        stats = PlayerStats(
            accPp = acc,
            passPp = pass,
            techPp = tech,
            lastWeekPp = 100.0,
            lastWeekRank = 10,
            lastWeekCountryRank = 1,
            averageRankedAccuracy = 0.9,
            topPp = 300.0,
            totalPlayCount = 1,
            rankedPlayCount = 1,
        ),
    )

    private val alice = player("a", acc = 7116.78, tech = 901.18, pass = 934.32)
    private val bob = player("b", acc = 5200.0, tech = 640.0, pass = 1100.0)
    private val nobody = player("c", acc = 0.0, tech = 0.0, pass = 0.0)

    private fun show(a: Player, b: Player, widthDp: Int, fontScale: Float = 1f) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BlStatsTheme {
                    Box(Modifier.width(widthDp.dp)) {
                        WinsCard(result = ComparisonResult(a, b, maps = emptyList()))
                    }
                }
            }
        }
    }

    private fun triangles() = composeRule.onAllNodesWithContentDescription("Skill triangle", substring = true)

    private fun triangleBounds(index: Int): Rect = triangles()[index].fetchSemanticsNode().boundsInRoot

    private fun bounds(text: String): Rect =
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun assertWholeOnOneLine(text: String) {
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.first()
        assertEquals("'$text' must take one line", 1, layout.lineCount)
        assertFalse("'$text' must not be ellipsized", layout.isLineEllipsized(0))
        assertTrue("'$text' must fit its node", layout.getLineRight(0) <= node.size.width)
    }

    @Test
    fun `both triangles are shown with the values of their own player`() {
        show(alice, bob, widthDp = PHONE_411)

        triangles().assertCountEquals(2)
        composeRule.onNode(hasContentDescription("Name a: Skill triangle: Acc 7,117 pp, Tech 901 pp, Pass 934 pp"))
            .assertExists()
        composeRule.onNode(hasContentDescription("Name b: Skill triangle: Acc 5,200 pp, Tech 640 pp, Pass 1,100 pp"))
            .assertExists()
        assertTrue("A must be left of B", triangleBounds(0).center.x < triangleBounds(1).center.x)
    }

    @Test
    fun `each triangle is described together with the name of its player`() {
        show(alice, bob, widthDp = PHONE_411)

        triangles().assertCountEquals(2)
        triangles()[0].assertContentDescriptionEquals(
            "Name a: Skill triangle: Acc 7,117 pp, Tech 901 pp, Pass 934 pp",
        )
        triangles()[1].assertContentDescriptionEquals(
            "Name b: Skill triangle: Acc 5,200 pp, Tech 640 pp, Pass 1,100 pp",
        )
    }

    @Test
    fun `on a wide card the triangles flank the score in one row`() {
        show(alice, bob, widthDp = PHONE_411)

        val score = bounds("0 : 0")
        assertTrue(triangleBounds(0).right <= score.left)
        assertTrue(score.right <= triangleBounds(1).left)
        assertEquals(triangleBounds(0).center.y, triangleBounds(1).center.y, 1f)
        assertTrue(
            "score is level with the triangles",
            score.center.y in triangleBounds(0).top..triangleBounds(0).bottom,
        )
    }

    @Test
    fun `a player without skills loses the triangle, the score stays centred`() {
        show(alice, nobody, widthDp = PHONE_411)

        triangles().assertCountEquals(1)
        val card = composeRule.onNodeWithText("Maps won", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val score = bounds("0 : 0")
        assertEquals("score centre equals the title centre", card.center.x, score.center.x, 1f)
    }

    @Test
    fun `without skills on both sides no triangle is drawn`() {
        show(nobody, nobody, widthDp = PHONE_411)

        triangles().assertCountEquals(0)
    }

    @Test
    fun `at 360 dp and a large font the triangles go below the score in one row and nothing is cut`() {
        show(alice, bob, widthDp = PHONE_360, fontScale = 1.3f)

        listOf("Maps won", "0 : 0", "Common maps: 0 · ties: 0").forEach(::assertWholeOnOneLine)
        val score = bounds("0 : 0")
        val a = triangleBounds(0)
        val b = triangleBounds(1)
        assertTrue("triangles are below the score", a.top >= score.bottom && b.top >= score.bottom)
        assertEquals("one row", a.top, b.top, 1f)
        assertTrue(a.right <= b.left)
    }

    @Test
    fun `triangles fade in with the score and swap sides with the players`() {
        var result by mutableStateOf(ComparisonResult(alice, bob, maps = emptyList()))
        var entrance by mutableStateOf(StatEntrance("a>b", animate = true))
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme { WinsCard(result = result, entrance = entrance) }
        }
        fun alpha(tag: String) = composeRule.onNodeWithTag(tag, useUnmergedTree = true)
            .fetchSemanticsNode().config[StatEntranceAlphaKey]()

        advanceFrames(1)
        assertEquals(0f, alpha(statEntranceValueTag(1, left = true)), 0.001f)
        assertEquals(0f, alpha(statEntranceValueTag(1, left = false)), 0.001f)
        // Описание стоит на обёртке, а не на прозрачном рисунке: оно доступно, пока рисунок скрыт.
        triangles().assertCountEquals(2)

        advanceFrames(SETTLE_FRAMES)
        assertEquals(1f, alpha(statEntranceValueTag(1, left = true)), 0.001f)
        assertEquals(1f, alpha(statEntranceValueTag(1, left = false)), 0.001f)

        composeRule.runOnUiThread {
            result = ComparisonResult(bob, alice, maps = emptyList())
            entrance = StatEntrance("b>a", animate = true, swap = true)
        }
        advanceFrames(4)
        assertEquals(0f, alpha(statEntranceValueTag(1, left = true)), 0.001f)
        assertEquals(0f, alpha(statEntranceValueTag(1, left = false)), 0.001f)
        advanceFrames(SETTLE_FRAMES)
        assertEquals(1f, alpha(statEntranceValueTag(1, left = true)), 0.001f)
        composeRule.onAllNodesWithContentDescription("Skill triangle", substring = true)[0]
            .assertContentDescriptionEquals("Name b: Skill triangle: Acc 5,200 pp, Tech 640 pp, Pass 1,100 pp")
    }

    /** Кадр за кадром с чтением дерева: так же, как в StatEntranceTest, иначе композиция отстаёт от часов. */
    private fun advanceFrames(count: Int) {
        repeat(count) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode()
        }
    }

    private companion object {
        const val SETTLE_FRAMES = 120

        // Ширина карточки на экране 411 и 360 dp: список даёт по 16 dp с каждого края.
        const val PHONE_411 = 411 - 32
        const val PHONE_360 = 360 - 32
    }
}
