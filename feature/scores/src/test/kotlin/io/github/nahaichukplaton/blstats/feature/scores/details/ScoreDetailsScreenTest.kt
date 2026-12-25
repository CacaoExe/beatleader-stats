package io.github.nahaichukplaton.blstats.feature.scores.details

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.HandStats
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreStats
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.scores.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.scores.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
class ScoreDetailsScreenTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val ranked = Score(
        id = 1L,
        playerId = "76561190000000001",
        leaderboardId = "1a0b691",
        map = MapInfo(
            hash = "cecc89118b3a75ea7d65ceff5949b3ef19fea716",
            name = "Empires",
            subName = "",
            author = "Author",
            mapper = "Mapper",
            coverUrl = null,
            bpm = 120.0,
            duration = 173.seconds,
        ),
        difficulty = MapDifficulty(difficulty = Difficulty.ExpertPlus, mode = "Standard", stars = 9.87, ranked = true),
        accuracy = 0.9642,
        pp = 412.35,
        rank = 12,
        modifiers = emptyList(),
        missedNotes = 0,
        badCuts = 0,
        fullCombo = true,
        maxCombo = 1024,
        baseScore = 1_163_520,
        modifiedScore = 1_163_520,
        bombCuts = 0,
        wallsHit = 0,
        pauses = 0,
        postedAt = Instant.parse("2026-11-01T12:00:00Z"),
        hasReplay = false,
    )

    private val alice = SampleData.alice.copy(id = "other-id", country = "UA")
    private val aliceText = "\uD83C\uDDFA\uD83C\uDDE6 Alice"

    private val unranked = ranked.copy(
        accuracy = 0.8731,
        pp = 0.0,
        fullCombo = false,
        maxCombo = 900,
    )

    private val hand = HandStats(
        averageCut = 105.9,
        misses = 0,
        badCuts = 0,
        bombCuts = 0,
        timing = 0.03,
        preswing = 1.2,
        postswing = 1.2,
    )

    private val stats = ScoreStats(
        left = hand,
        right = hand.copy(averageCut = 107.9),
        gridAccuracy = emptyList(),
        fcAccuracy = 0.9712,
        accuracyGraph = emptyList(),
        maxCombo = 1024,
        pauseCount = 0,
        pauseDuration = 0.seconds,
        won = true,
        failTime = null,
    )

    private fun show(
        score: Score,
        fontScale: Float = 1f,
        player: PlayerState = PlayerState.Loaded(alice),
        onEvent: (ScoreDetailsEvent) -> Unit = {},
    ) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                BlStatsTheme(palette = SaberPalette) {
                    ScoreDetailsScreen(
                        state = ScoreDetailsUiState(
                            score = ScoreState.Loaded(score),
                            stats = StatsState.Unavailable,
                            player = player,
                        ),
                        onEvent = onEvent,
                    )
                }
            }
        }
    }

    private fun showState(state: ScoreDetailsUiState, onEvent: (ScoreDetailsEvent) -> Unit = {}) {
        // Индикаторы крутятся бесконечно: без остановки часов тест не дождался бы покоя.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) { ScoreDetailsScreen(state = state, onEvent = onEvent) }
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    @Test
    fun `loading score announces one description`() {
        showState(ScoreDetailsUiState(score = ScoreState.Loading))

        composeRule.onAllNodes(hasContentDescription("Loading score")).assertCountEquals(1)
    }

    @Test
    fun `loading stats announces one description and loaded stats do not`() {
        showState(ScoreDetailsUiState(score = ScoreState.Loaded(ranked), stats = StatsState.Loading))
        composeRule.onAllNodes(hasContentDescription("Loading score statistics")).assertCountEquals(1)
        composeRule.onAllNodes(hasContentDescription("Loading score")).assertCountEquals(0)
    }

    @Test
    fun `loaded score has no loading description`() {
        showState(ScoreDetailsUiState(score = ScoreState.Loaded(ranked), stats = StatsState.Loaded(stats)))

        composeRule.onAllNodes(hasContentDescription("Loading score statistics")).assertCountEquals(0)
        composeRule.onAllNodes(hasContentDescription("Loading score")).assertCountEquals(0)
    }

    private fun inside(tag: String, text: String) =
        composeRule.onAllNodes(hasText(text) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)

    private fun assertIn(tag: String, text: String) {
        assert(inside(tag, text).fetchSemanticsNodes().isNotEmpty()) { "'$text' not found in $tag" }
    }

    private fun assertNotIn(tag: String, text: String) {
        assert(inside(tag, text).fetchSemanticsNodes().isEmpty()) { "'$text' unexpectedly found in $tag" }
    }

    @Test
    fun `hero has accuracy only for an unranked score`() {
        show(unranked)

        assertIn(ScoreHeroTag, "87.31%")
        assertIn(ScoreHeroTag, "Accuracy")
        assertNotIn(ScoreHeroTag, "PP")
    }

    @Test
    fun `hero has accuracy and pp for a ranked score`() {
        show(ranked)

        assertIn(ScoreHeroTag, "96.42%")
        assertIn(ScoreHeroTag, "PP")
        assertIn(ScoreHeroTag, "412.35pp")
    }

    private fun textLayoutOf(tag: String, text: String): TextLayoutResult {
        val node = inside(tag, text).onFirst().fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first()
    }

    @Test
    fun `hero shows accuracy and pp in the same text style`() {
        show(ranked)

        val accuracy = textLayoutOf(ScoreHeroTag, "96.42%").layoutInput.style
        val pp = textLayoutOf(ScoreHeroTag, "412.35pp").layoutInput.style
        assertEquals(accuracy.fontSize, pp.fontSize)
        assertEquals(accuracy.fontWeight, pp.fontWeight)
        val accuracyLabel = textLayoutOf(ScoreHeroTag, "Accuracy").layoutInput.style
        val ppLabel = textLayoutOf(ScoreHeroTag, "PP").layoutInput.style
        assertEquals(accuracyLabel.fontSize, ppLabel.fontSize)
    }

    @Test
    fun `hero puts pp beside accuracy and splits the row in halves`() {
        show(ranked)

        val accuracy = inside(ScoreHeroTag, "Accuracy").onFirst().fetchSemanticsNode().boundsInRoot
        val pp = inside(ScoreHeroTag, "PP").onFirst().fetchSemanticsNode().boundsInRoot
        assertEquals(accuracy.top, pp.top)
        val hero = composeRule.onNodeWithTag(ScoreHeroTag).fetchSemanticsNode().boundsInRoot
        val center = hero.center.x
        assertTrue("accuracy must start in the left half", accuracy.left < center)
        // Правая половина начинается сразу за серединой (минус полшага), а не прижата к краю.
        assertTrue("pp must start right after the middle", pp.left > center && pp.left - center < hero.width * 0.1f)
    }

    private val longPp = ranked.copy(pp = 356.37, accuracy = 0.8797)

    private fun boundsOf(text: String) = inside(ScoreHeroTag, text).onFirst().fetchSemanticsNode().boundsInRoot

    @Test
    @Config(qualifiers = "w360dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `hero keeps long pp on one line beside accuracy`() {
        show(longPp)

        assertEquals(1, textLayoutOf(ScoreHeroTag, "87.97%").lineCount)
        assertEquals(1, textLayoutOf(ScoreHeroTag, "356.37pp").lineCount)
        assertEquals(boundsOf("Accuracy").top, boundsOf("PP").top)
        assertTrue("pp must not overlap accuracy", boundsOf("87.97%").right < boundsOf("356.37pp").left)
    }

    @Test
    @Config(qualifiers = "w240dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `hero moves pp below accuracy when both do not fit in a row`() {
        show(longPp)

        assertEquals(1, textLayoutOf(ScoreHeroTag, "87.97%").lineCount)
        assertEquals(1, textLayoutOf(ScoreHeroTag, "356.37pp").lineCount)
        assertTrue("pp must be below accuracy", boundsOf("PP").top >= boundsOf("87.97%").bottom)
        assertEquals(boundsOf("Accuracy").left, boundsOf("PP").left)
    }

    private fun showWithStats(stats: ScoreStats) {
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                ScoreDetailsScreen(
                    state = ScoreDetailsUiState(
                        score = ScoreState.Loaded(ranked),
                        stats = StatsState.Loaded(stats),
                        player = PlayerState.Loaded(alice),
                    ),
                    onEvent = {},
                )
            }
        }
    }

    private fun topOf(text: String) =
        inside(ScoreDetailsCardTag, text).onFirst().fetchSemanticsNode().positionInRoot.y

    @Test
    fun `details card holds fc accuracy above both hands`() {
        showWithStats(stats)

        assertIn(ScoreDetailsCardTag, "FC accuracy")
        assertIn(ScoreDetailsCardTag, "97.12%")
        assertIn(ScoreDetailsCardTag, "Left hand")
        assertIn(ScoreDetailsCardTag, "Right hand")
        assertIn(ScoreDetailsCardTag, "105.9")
        assertIn(ScoreDetailsCardTag, "107.9")
        assertTrue("FC accuracy must be above the hands", topOf("FC accuracy") < topOf("Left hand"))
        assertEquals(topOf("Left hand"), topOf("Right hand"))
        composeRule.onAllNodes(hasTestTag(ScoreDetailsCardTag)).assertCountEquals(1)
    }

    @Test
    fun `details card omits fc accuracy when missing`() {
        showWithStats(stats.copy(fcAccuracy = 0.0))

        assertNotIn(ScoreDetailsCardTag, "FC accuracy")
        assertIn(ScoreDetailsCardTag, "Left hand")
        assertIn(ScoreDetailsCardTag, "Right hand")
    }

    @Test
    fun `details card omits hands when missing`() {
        val none = hand.copy(averageCut = 0.0)
        showWithStats(stats.copy(left = none, right = none))

        assertIn(ScoreDetailsCardTag, "FC accuracy")
        assertNotIn(ScoreDetailsCardTag, "Left hand")
    }

    @Test
    fun `details card is absent when there is nothing to show`() {
        val none = hand.copy(averageCut = 0.0)
        showWithStats(stats.copy(fcAccuracy = 0.0, left = none, right = none))

        composeRule.onAllNodes(hasTestTag(ScoreDetailsCardTag)).assertCountEquals(0)
    }

    @Test
    fun `summary has rank points and combo and marks full combo`() {
        show(ranked)

        assertIn(ScoreSummaryTag, "#12")
        assertIn(ScoreSummaryTag, "1,163,520")
        assertIn(ScoreSummaryTag, "1,024")
        assertIn(ScoreSummaryTag, "FC")
        assertNotIn(ScoreHeroTag, "#12")
    }

    @Test
    fun `summary has a dash for an unknown rank`() {
        show(ranked.copy(rank = 0))

        assertIn(ScoreSummaryTag, "#—")
        assertNotIn(ScoreSummaryTag, "#0")
    }

    @Test
    fun `mistakes show the value and the label of each segment`() {
        show(ranked.copy(missedNotes = 3, pauses = 2))

        val misses = inside(ScoreMistakesTag, "Missed notes").onFirst().fetchSemanticsNode().positionInRoot
        val missesValue = inside(ScoreMistakesTag, "3").onFirst().fetchSemanticsNode().positionInRoot
        assertTrue("value must be above the label", missesValue.y < misses.y)
        assertEquals(misses.x, missesValue.x)
        val pauses = inside(ScoreMistakesTag, "Pauses").onFirst().fetchSemanticsNode().positionInRoot
        val pausesValue = inside(ScoreMistakesTag, "2").onFirst().fetchSemanticsNode().positionInRoot
        assertTrue("value must be above the label", pausesValue.y < pauses.y)
        listOf("Bad cuts", "Bombs hit", "Walls hit").forEach { assertIn(ScoreMistakesTag, it) }
    }

    @Test
    @Config(qualifiers = "w328dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `missed notes label stays whole on a narrow screen with large font`() {
        show(ranked.copy(missedNotes = 123), fontScale = 1.3f)

        val layout = textLayoutOf(ScoreMistakesTag, "Missed notes")
        val label = inside(ScoreMistakesTag, "Missed notes").onFirst().fetchSemanticsNode()
        val card = composeRule.onNodeWithTag(ScoreMistakesTag).fetchSemanticsNode()
        assertEquals(1, layout.lineCount)
        // hasVisualOverflow не годится: он виден и у целой строки (см. ProfileScreenTest).
        assertTrue("label must fit its node", layout.getLineRight(0) <= label.size.width)
        // boundsInRoot обрезан родителями, поэтому правый край считаем по позиции и размеру.
        assertTrue(
            "label must stay inside the card",
            label.positionInRoot.x + label.size.width <= card.positionInRoot.x + card.size.width,
        )
    }

    @Test
    fun `header spells out modifiers`() {
        show(ranked.copy(modifiers = listOf("PM", "ZZ")))

        composeRule.onAllNodes(hasText("Pro Mode, ZZ")).assertCountEquals(1)
    }

    @Test
    fun `summary does not mark full combo when there is none`() {
        show(unranked)

        assertIn(ScoreSummaryTag, "900")
        assertNotIn(ScoreSummaryTag, "FC")
    }

    @Test
    fun `map leaderboard button opens the leaderboard of the score`() {
        val events = mutableListOf<ScoreDetailsEvent>()
        show(ranked, onEvent = events::add)

        composeRule.onNode(hasText("Map leaderboard")).performClick()

        assertEquals(listOf<ScoreDetailsEvent>(ScoreDetailsEvent.OpenMapLeaderboard("1a0b691")), events)
    }

    @Test
    fun `share button sends the share text of the score`() {
        val events = mutableListOf<ScoreDetailsEvent>()
        show(ranked.copy(hasReplay = true), onEvent = events::add)

        composeRule.onNode(hasContentDescription("Share score")).performClick()

        val share = events.single() as ScoreDetailsEvent.Share
        assertEquals(
            "Alice — Empires [Expert+]\n96.42% · 412.35pp · #12\nhttps://replay.beatleader.com/?scoreId=1",
            share.text,
        )
    }

    @Test
    fun `player row sits between the map and the highlight button`() {
        show(ranked.copy(hasReplay = true))

        val row = composeRule.onNodeWithTag(ScorePlayerTag).fetchSemanticsNode().boundsInRoot
        val leaderboard = composeRule.onNode(hasText("Map leaderboard")).fetchSemanticsNode().boundsInRoot
        val highlight = composeRule.onNode(hasText("Watch highlight")).fetchSemanticsNode().boundsInRoot
        assertTrue("the row must be under the map", row.top >= leaderboard.bottom)
        assertTrue("the row must be above the highlight button", row.bottom <= highlight.top)
        assertEquals("the row must be as wide as the button", highlight.width, row.width, 1f)
    }

    @Test
    fun `player row opens the profile of the score author`() {
        val events = mutableListOf<ScoreDetailsEvent>()
        show(ranked, onEvent = events::add)

        composeRule.onNodeWithTag(ScorePlayerTag).assertHeightIsAtLeast(48.dp).performClick()

        // Именно ID из скора: ответ с профилем может прийти под другим ID (алиас).
        assertEquals(listOf<ScoreDetailsEvent>(ScoreDetailsEvent.OpenPlayer(ranked.playerId)), events)
    }

    @Test
    fun `player row has one name and names its action`() {
        val events = mutableListOf<ScoreDetailsEvent>()
        show(ranked, onEvent = events::add)

        val row = composeRule.onNodeWithTag(ScorePlayerTag)
        val config = row.fetchSemanticsNode().config
        assertEquals(listOf(aliceText), config[SemanticsProperties.Text].map { it.text })
        assertFalse(config.contains(SemanticsProperties.ContentDescription))
        assertEquals(Role.Button, config[SemanticsProperties.Role])
        assertEquals("Open profile", config[SemanticsActions.OnClick].label)
        row.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, events.size)
    }

    @Test
    fun `player that did not load still leads to the profile`() {
        val events = mutableListOf<ScoreDetailsEvent>()
        show(ranked, player = PlayerState.Unavailable, onEvent = events::add)

        composeRule.onNode(hasText("View profile")).performClick()

        assertEquals(listOf<ScoreDetailsEvent>(ScoreDetailsEvent.OpenPlayer(ranked.playerId)), events)
    }

    @Test
    fun `share text has no name until the player loads`() {
        val events = mutableListOf<ScoreDetailsEvent>()
        showState(
            ScoreDetailsUiState(
                score = ScoreState.Loaded(ranked),
                stats = StatsState.Unavailable,
                player = PlayerState.Loading,
            ),
            onEvent = events::add,
        )

        composeRule.onNode(hasContentDescription("Share score")).performClick()
        composeRule.mainClock.advanceTimeByFrame()

        assertTrue((events.single() as ScoreDetailsEvent.Share).text.startsWith("Empires [Expert+]"))
    }

    @Test
    fun `loading player is a placeholder that can not be tapped`() {
        showState(ScoreDetailsUiState(score = ScoreState.Loaded(ranked), stats = StatsState.Unavailable))

        composeRule.onAllNodes(hasContentDescription("Loading player")).assertCountEquals(1)
        composeRule.onNodeWithTag(ScorePlayerTag).assertHasNoClickAction()
    }

    /** Высота строки во всех состояниях по очереди, чтобы содержимое под ней не прыгало. */
    private fun assertSameHeightInAllStates(fontScale: Float) {
        var player by mutableStateOf<PlayerState>(PlayerState.Loading)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(palette = SaberPalette) { ScorePlayerRow(player = player, onClick = {}) }
            }
        }
        val heights = listOf(PlayerState.Loading, PlayerState.Loaded(alice), PlayerState.Unavailable).map {
            player = it
            repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
            composeRule.onNodeWithTag(ScorePlayerTag).fetchSemanticsNode().size.height
        }
        assertEquals("heights: $heights", 1, heights.toSet().size)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `player row keeps its height while the player loads`() = assertSameHeightInAllStates(fontScale = 1f)

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `player row keeps its height while the player loads with double font`() =
        assertSameHeightInAllStates(fontScale = 2f)

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `long player name takes one line at 320dp with double font`() {
        val long = alice.copy(name = "A Very Long Player Name That Never Fits")
        show(ranked, fontScale = 2f, player = PlayerState.Loaded(long))

        val name = composeRule.onNode(hasText("A Very Long", substring = true), useUnmergedTree = true)
        val results = mutableListOf<TextLayoutResult>()
        name.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.first()
        assertEquals(1, layout.lineCount)
        assertTrue("the name must end with an ellipsis", layout.isLineEllipsized(0))
        // didOverflowHeight не годится: он истинный у любого текста, сокращённого по maxLines.
        assertTrue("the line must not be cut in height", layout.getLineBottom(0) <= layout.size.height)
        val row = composeRule.onNodeWithTag(ScorePlayerTag).fetchSemanticsNode().boundsInRoot
        val text = name.fetchSemanticsNode()
        assertTrue(text.positionInRoot.y >= row.top && text.positionInRoot.y + text.size.height <= row.bottom)
        assertTrue(text.positionInRoot.x + text.size.width <= row.right)
    }

    private val longTitle = ranked.copy(
        map = ranked.map.copy(name = "A Rather Long Title"),
        modifiers = listOf("PM", "FS"),
    )

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `header keeps both buttons and wraps the title at 360dp with large font`() {
        show(longTitle, fontScale = 1.3f)

        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val title = composeRule.onNode(hasText("A Rather Long Title")).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        title.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.first()
        assertTrue("title must wrap, not be cut", layout.lineCount >= 2 && !layout.hasVisualOverflow)
        val buttons = listOf(hasText("Map leaderboard"), hasContentDescription("Share score")).map { matcher ->
            composeRule.onNode(matcher).assertIsDisplayed()
            composeRule.onNode(matcher).fetchSemanticsNode().boundsInRoot
        }
        buttons.forEach { assertTrue("button must stay on screen: $it", it.left >= 0f && it.right <= root.right) }
        val share = buttons.last()
        assertTrue("share must sit right of the title", share.left >= title.boundsInRoot.right)
        assertTrue("share must sit at the top of the title block", share.top <= title.boundsInRoot.top + share.height)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `player row ends with an arrow and its placeholder has none`() {
        var player by mutableStateOf<PlayerState>(PlayerState.Loading)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) { ScorePlayerRow(player = player, onClick = {}) }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onAllNodes(hasTestTag(ScorePlayerArrowTag), useUnmergedTree = true).assertCountEquals(0)

        listOf(PlayerState.Loaded(alice), PlayerState.Unavailable).forEach {
            player = it
            repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
            val arrow = composeRule.onNodeWithTag(ScorePlayerArrowTag, useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            val row = composeRule.onNodeWithTag(ScorePlayerTag).getUnclippedBoundsInRoot()
            assertEquals(24f, arrow.width.value, 0.5f)
            assertEquals(12f, (row.right - arrow.right).value, 0.5f)
        }
    }

    @Test
    fun `arrow is mirrored in right to left layouts`() {
        val arrow = RuntimeEnvironment.getApplication().getDrawable(R.drawable.ic_chevron_right)

        assertTrue(checkNotNull(arrow).isAutoMirrored)
    }
}
