package io.github.nahaichukplaton.blstats.feature.maps.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.BeatMapDifficulty
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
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
class MapRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sample = SampleData.beatMaps.first()

    private fun difficulty(difficulty: Difficulty, stars: Double?, mode: String = "Standard") = BeatMapDifficulty(
        leaderboardId = "$mode$difficulty",
        difficulty = MapDifficulty(difficulty, mode, stars, ranked = stars != null),
        attempts = 1,
    )

    private val fiveStars = sample.copy(
        difficulties = Difficulty.entries.map { difficulty(it, it.apiValue + 5.23) },
    )
    private val fiveStarTexts = listOf("6.2★", "8.2★", "10.2★", "12.2★", "14.2★")

    @Suppress("LongParameterList") // Каждый параметр меняет свою часть строки.
    private fun show(
        map: BeatMap,
        width: Dp = 393.dp,
        fontScale: Float = 1f,
        place: Int? = null,
        caption: String? = null,
        onClick: () -> Unit = {},
    ) = composeRule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            BlStatsTheme(shapes = shapes) {
                Box(Modifier.width(width)) { MapRow(map, onClick, Modifier.testTag("row"), place, caption) }
            }
        }
    }

    private var shapes by mutableStateOf(AllShapes.first())

    private fun text(text: String) = composeRule.onNodeWithText(text, useUnmergedTree = true)

    @Test
    fun `row shows the map and opens it`() {
        var clicks = 0
        show(sample, onClick = { clicks++ })

        text(sample.info.name).assertExists()
        text("${sample.info.author} · ${sample.info.mapper}").assertExists()
        composeRule.onNodeWithTag("row").performClick()

        assertEquals(1, clicks)
        composeRule.onAllNodesWithText("#", substring = true, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `place and caption are shown when given`() {
        show(sample, place = 1, caption = "50 plays")

        text("50 plays").assertExists()
        val place = text("#1").getBoundsInRoot()
        assertTrue("place is not before the name", place.right <= text(sample.info.name).getBoundsInRoot().left)
    }

    @Test
    fun `ranked difficulties show stars and the others their name`() {
        show(sample.copy(difficulties = listOf(difficulty(Difficulty.Hard, null), difficulty(Difficulty.Expert, 8.69))))

        text("Hard").assertExists()
        text("8.7★").assertExists()
        composeRule.onNodeWithContentDescription("Expert, 8.7 stars", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `missing author or mapper leaves no dangling dot`() {
        show(sample.copy(info = sample.info.copy(author = "", mapper = "Mapper")))

        text("Mapper").assertExists()
    }

    @Test
    fun `other modes do not repeat the standard difficulties`() {
        val standard = difficulty(Difficulty.ExpertPlus, 9.0)
        val lawless = difficulty(Difficulty.ExpertPlus, null, mode = "Lawless")
        val oneSaber = difficulty(Difficulty.Expert, null, mode = "OneSaber")

        assertEquals(
            listOf(standard.difficulty),
            sample.copy(difficulties = listOf(standard, lawless)).rowDifficulties(),
        )
        assertEquals(
            listOf(lawless.difficulty),
            sample.copy(difficulties = listOf(lawless, oneSaber)).rowDifficulties(),
        )
        assertEquals(emptyList<MapDifficulty>(), sample.copy(difficulties = emptyList()).rowDifficulties())
    }

    @Test
    fun `five badges stand in one line on a phone`() {
        // Настоящая карта: Venomous Firefly.
        val stars = listOf(5.08, 6.54, 7.91, 10.71, 12.62)
        val difficulties = Difficulty.entries.zip(stars) { level, value -> difficulty(level, value) }
        show(sample.copy(difficulties = difficulties), width = 361.dp)

        AllShapes.forEach { next ->
            composeRule.runOnIdle { shapes = next }
            val tops = listOf("5.1★", "6.5★", "7.9★", "10.7★", "12.6★").map { text(it).getBoundsInRoot().top }
            assertEquals(1, tops.toSet().size)
        }
    }

    @Test
    fun `nothing but the long name is cut on a narrow screen with a large font`() {
        show(fiveStars, width = 288.dp, fontScale = 2f, place = 100, caption = "1,234 plays")

        AllShapes.forEach { next ->
            composeRule.runOnIdle { shapes = next }
            val row = composeRule.onNodeWithTag("row").getBoundsInRoot()
            (fiveStarTexts + "#100" + "1,234 plays").forEach { shown ->
                val node = text(shown)
                val layouts = mutableListOf<TextLayoutResult>()
                node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                val layout = layouts.single()
                // hasVisualOverflow срабатывает и на долях пикселя, поэтому размеры сравниваются с запасом.
                val needed = layout.getLineRight(0) - layout.getLineLeft(0)
                assertTrue("$shown needs $needed px of ${layout.size.width}", needed <= layout.size.width + 1f)
                assertTrue("$shown is cut in height", layout.multiParagraph.height <= layout.size.height + 1f)
                assertEquals("$shown is wrapped", 1, layout.lineCount)
                val bounds = node.getBoundsInRoot()
                assertTrue("$shown is outside the row", bounds.right <= row.right && bounds.bottom <= row.bottom)
            }
        }
    }

    @Test
    fun `skeleton is as high as the row`() {
        composeRule.setContent {
            BlStatsTheme {
                Column {
                    MapRow(fiveStars, {}, Modifier.testTag("row"))
                    MapRowSkeleton(rememberShimmer(), Modifier.testTag("skeleton"))
                }
            }
        }

        val row = composeRule.onNodeWithTag("row").getBoundsInRoot().height
        assertEquals(row.value, composeRule.onNodeWithTag("skeleton").getBoundsInRoot().height.value, 1f)
    }
}
