package io.github.nahaichukplaton.blstats.feature.scores.board

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.LeaderboardEntry
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.MapLeaderboard
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class MapLeaderboardScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val alice = SampleData.alice
    private val bob = SampleData.bob.copy(country = "FR")

    private val board = MapLeaderboard(
        id = "demo1",
        map = SampleData.maps.first(),
        difficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 10.2, ranked = true),
        totalPlays = 1234,
    )

    private fun entry(rank: Int, player: Player, pp: Double = 301.5) =
        LeaderboardEntry(
            scoreId = rank.toLong(),
            rank = rank,
            player = player,
            accuracy = 0.9712,
            pp = pp,
            fullCombo = rank != 2,
            missedNotes = 2,
            badCuts = 1,
            postedAt = Instant.EPOCH,
        )

    private val entries = listOf(entry(1, bob), entry(2, alice))
    private val myScore = SampleData.scores.first().copy(id = 77, rank = 1001, accuracy = 0.8797, pp = 356.4)

    private val loadedState = MapLeaderboardUiState(
        header = LeaderboardHeader.Loaded(board),
        myPlayerId = alice.id,
        country = "UA",
        yourPlace = myScore,
    )

    private fun show(
        state: MapLeaderboardUiState = loadedState,
        data: PagingData<LeaderboardEntry> = PagingData.from(entries),
        fontScale: Float = 1f,
        onEvent: (MapLeaderboardEvent) -> Unit = {},
    ) {
        // Не flowOf: в GraphicsMode NATIVE строки из него могут не успеть появиться.
        val rows = MutableStateFlow(data)
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                BlStatsTheme(palette = SaberPalette) {
                    MapLeaderboardScreen(
                        state = state,
                        entries = rows.collectAsLazyPagingItems(),
                        onEvent = onEvent,
                    )
                }
            }
        }
    }

    private fun inside(tag: String, text: String, substring: Boolean = false) =
        composeRule.onAllNodes(hasText(text, substring) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)

    @Test
    fun `header shows the map, mapper, difficulty and plays`() {
        show()

        inside(MapLeaderboardHeaderTag, "Falling Stars").assertCountEquals(1)
        inside(MapLeaderboardHeaderTag, "Demo Artist · Demo Mapper").assertCountEquals(1)
        inside(MapLeaderboardHeaderTag, "Expert+ · 10.20★").assertCountEquals(1)
        inside(MapLeaderboardHeaderTag, "Plays: 1,234").assertCountEquals(1)
    }

    @Test
    fun `header hides the plays when they belong to another scope`() {
        show(state = loadedState.copy(scope = LeaderboardScope.Country))

        inside(MapLeaderboardHeaderTag, "Falling Stars").assertCountEquals(1)
        inside(MapLeaderboardHeaderTag, "Plays", substring = true).assertCountEquals(0)
    }

    @Test
    fun `switch offers global and my country and reports the choice`() {
        val events = mutableListOf<MapLeaderboardEvent>()
        show(onEvent = events::add)

        composeRule.onNodeWithText("Global").assertIsSelected()
        composeRule.onNodeWithText("\uD83C\uDDFA\uD83C\uDDE6 UA").performClick()

        assertEquals(listOf<MapLeaderboardEvent>(MapLeaderboardEvent.ScopeSelected(LeaderboardScope.Country)), events)
    }

    @Test
    fun `switch is hidden without my profile`() {
        show(state = loadedState.copy(myPlayerId = null, country = null, yourPlace = null))

        composeRule.onAllNodes(hasText("Global")).assertCountEquals(0)
    }

    @Test
    fun `my row is highlighted and the others are not`() {
        show()

        composeRule.onAllNodes(hasTestTag(MyEntryTag), useUnmergedTree = true).assertCountEquals(1)
        inside(MyEntryTag, "You").assertCountEquals(1)
        composeRule.onAllNodes(hasText("You"), useUnmergedTree = true).assertCountEquals(1)
        inside(MyEntryTag, "Alice", substring = true).assertCountEquals(1)
    }

    @Test
    fun `no row is highlighted without my profile`() {
        show(state = loadedState.copy(myPlayerId = null, country = null, yourPlace = null))

        composeRule.onAllNodes(hasTestTag(MyEntryTag), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `unknown ranks are dashes and the rows keep their order`() {
        show(
            state = loadedState.copy(yourPlace = myScore.copy(rank = 0)),
            data = PagingData.from(listOf(entry(1, bob), entry(0, alice))),
        )

        inside(MyEntryTag, "#—").assertCountEquals(1)
        inside(YourPlaceTag, "#—").assertCountEquals(1)
        composeRule.onAllNodes(hasText("#0"), useUnmergedTree = true).assertCountEquals(0)
        val first = composeRule.onNodeWithText("#1", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
        val second = composeRule.onNode(hasText("#—") and hasAnyAncestor(hasTestTag(MyEntryTag)), true)
            .fetchSemanticsNode().positionInRoot.y
        assertTrue("#1 at $first, unknown at $second", first < second)
    }

    @Test
    fun `row shows rank, name, accuracy, pp and fc or misses`() {
        show()

        composeRule.onNodeWithText("#1").assertExists()
        composeRule.onNodeWithText("\uD83C\uDDEB\uD83C\uDDF7 Bob").assertExists()
        composeRule.onAllNodes(hasText("97.12%")).assertCountEquals(2)
        composeRule.onAllNodes(hasText("301.50pp")).assertCountEquals(2)
        composeRule.onAllNodes(hasText("FC")).assertCountEquals(1)
        composeRule.onNodeWithText("3 misses").assertExists()
    }

    @Test
    fun `unranked entry has no pp`() {
        show(data = PagingData.from(listOf(entry(1, bob, pp = 0.0))))

        composeRule.onAllNodes(hasText("0.00pp")).assertCountEquals(0)
        composeRule.onNodeWithText("97.12%").assertExists()
    }

    private val aliceText = "\uD83C\uDDFA\uD83C\uDDE6 Alice"
    private val bobText = "\uD83C\uDDEB\uD83C\uDDF7 Bob"

    private fun avatarOf(name: String) = composeRule.onNode(hasContentDescription("Open profile of $name"))

    @Test
    fun `tapping a row opens the score`() {
        val events = mutableListOf<MapLeaderboardEvent>()
        show(onEvent = events::add)

        composeRule.onNodeWithText(bobText).performClick()

        assertEquals(listOf<MapLeaderboardEvent>(MapLeaderboardEvent.OpenScore(1)), events)
    }

    @Test
    fun `tapping an avatar opens the player only`() {
        val events = mutableListOf<MapLeaderboardEvent>()
        show(onEvent = events::add)

        avatarOf("Bob").performClick()

        assertEquals(listOf<MapLeaderboardEvent>(MapLeaderboardEvent.OpenPlayer(bob.id)), events)
    }

    @Test
    fun `avatar target is 48dp up to its corners and the row takes the rest`() {
        val events = mutableListOf<MapLeaderboardEvent>()
        show(onEvent = events::add)

        val target = avatarOf("Bob").assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
        target.performTouchInput { click(topLeft + Offset(1f, 1f)) }
        target.performTouchInput { click(bottomRight - Offset(1f, 1f)) }
        target.performTouchInput { click(centerLeft - Offset(2f, 0f)) }
        target.performTouchInput { click(centerRight + Offset(2f, 0f)) }

        val player = MapLeaderboardEvent.OpenPlayer(bob.id)
        val score = MapLeaderboardEvent.OpenScore(1)
        assertEquals(listOf(player, player, score, score), events)
    }

    @Test
    fun `row and avatar are announced as separate actions`() {
        val events = mutableListOf<MapLeaderboardEvent>()
        show(onEvent = events::add)

        val row = composeRule.onNodeWithText(bobText)
        val config = row.fetchSemanticsNode().config
        assertEquals("Open score", config[SemanticsActions.OnClick].label)
        assertFalse("the row must not repeat the avatar", config.contains(SemanticsProperties.ContentDescription))
        row.performSemanticsAction(SemanticsActions.OnClick)
        avatarOf("Bob")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf(MapLeaderboardEvent.OpenScore(1), MapLeaderboardEvent.OpenPlayer(bob.id)), events)
    }

    @Test
    fun `my row says it is mine together with its action`() {
        show()

        val mine = composeRule.onNode(hasText("You") and hasClickAction()).fetchSemanticsNode().config
        assertEquals("Open score", mine[SemanticsActions.OnClick].label)
        // «You» читается один раз: текстом, без повтора в описании состояния.
        assertEquals(1, mine[SemanticsProperties.Text].count { it.text == "You" })
        assertFalse(mine.contains(SemanticsProperties.StateDescription))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `bigger avatar target does not change the row`() {
        show()

        val row = composeRule.onNode(hasText("#1") and hasClickAction()).assertHeightIsEqualTo(56.dp)
        val left = row.fetchSemanticsNode().positionInRoot.x
        val name = composeRule.onNodeWithText(bobText, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x
        // 12 dp поля, 44 dp номер, 8 dp зазор, 40 dp аватар, 8 dp зазор.
        val expected = with(composeRule.density) { 112.dp.toPx() }
        assertEquals(expected, name - left, 1f)
    }

    @Test
    fun `your place shows rank, accuracy and pp and opens the score`() {
        val events = mutableListOf<MapLeaderboardEvent>()
        show(onEvent = events::add)

        inside(YourPlaceTag, "Your place").assertCountEquals(1)
        inside(YourPlaceTag, "#1,001").assertCountEquals(1)
        inside(YourPlaceTag, "87.97%").assertCountEquals(1)
        inside(YourPlaceTag, "356.40pp").assertCountEquals(1)
        composeRule.onNodeWithTag(YourPlaceTag).performClick()

        assertEquals(listOf<MapLeaderboardEvent>(MapLeaderboardEvent.OpenScore(77)), events)
    }

    @Test
    fun `your place is hidden without a score`() {
        show(state = loadedState.copy(yourPlace = null))

        composeRule.onAllNodes(hasTestTag(YourPlaceTag)).assertCountEquals(0)
    }

    @Test
    fun `empty list says nobody has played`() {
        show(data = PagingData.empty(sourceLoadStates = loadStates()))

        composeRule.onNodeWithText("No results yet").assertExists()
        composeRule.onNodeWithText("Nobody has set a score on this map.").assertExists()
    }

    @Test
    fun `empty country list says nobody from the country has played`() {
        show(
            state = loadedState.copy(scope = LeaderboardScope.Country),
            data = PagingData.empty(sourceLoadStates = loadStates()),
        )

        composeRule.onNodeWithText("Nobody from your country has set a score on this map.").assertExists()
    }

    @Test
    fun `failed header shows the error and retries`() {
        val events = mutableListOf<MapLeaderboardEvent>()
        show(state = MapLeaderboardUiState(header = LeaderboardHeader.Failed(DataError.Network)), onEvent = events::add)

        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<MapLeaderboardEvent>(MapLeaderboardEvent.Retry), events)
    }

    private fun loadStates(
        refresh: LoadState = LoadState.NotLoading(false),
        append: LoadState = LoadState.NotLoading(false),
    ) =
        LoadStates(refresh = refresh, prepend = LoadState.NotLoading(true), append = append)

    @Test
    fun `refresh error with no rows shows the error with a retry`() {
        val error = LoadState.Error(DataErrorException(DataError.Network))
        show(data = PagingData.empty(sourceLoadStates = loadStates(refresh = error)))

        composeRule.onNodeWithText("Retry").assertExists()
        composeRule.onAllNodes(hasText("No results yet")).assertCountEquals(0)
    }

    @Test
    fun `append error keeps the rows and shows a retry`() {
        val error = LoadState.Error(DataErrorException(DataError.Network))
        show(data = PagingData.from(entries, sourceLoadStates = loadStates(append = error)))

        composeRule.onNodeWithText("Retry").assertExists()
        composeRule.onNodeWithText("\uD83C\uDDEB\uD83C\uDDF7 Bob").assertExists()
    }

    @Test
    fun `loading announces the header and the list once each and shows no empty or error state`() {
        composeRule.mainClock.autoAdvance = false
        show(
            state = loadedState.copy(header = LeaderboardHeader.Loading),
            data = PagingData.empty(sourceLoadStates = loadStates(refresh = LoadState.Loading)),
        )
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onAllNodes(hasContentDescription("Loading map")).assertCountEquals(1)
        composeRule.onAllNodes(hasContentDescription("Loading leaderboard")).assertCountEquals(1)
        composeRule.onAllNodes(hasText("No results yet")).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Retry")).assertCountEquals(0)
    }

    @Test
    fun `next page loading announces one description`() {
        composeRule.mainClock.autoAdvance = false
        show(data = PagingData.from(entries, sourceLoadStates = loadStates(append = LoadState.Loading)))
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onAllNodes(hasContentDescription("Loading more")).assertCountEquals(1)
    }

    @Test
    fun `loaded board has no loading description`() {
        show()

        composeRule.onAllNodes(hasContentDescription("Loading map")).assertCountEquals(0)
        composeRule.onAllNodes(hasContentDescription("Loading leaderboard")).assertCountEquals(0)
        composeRule.onAllNodes(hasContentDescription("Loading more")).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `rows and your place stay inside the screen at 360dp with large font`() {
        show(fontScale = 1.3f)

        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        listOf(YourPlaceTag, MyEntryTag).forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertTrue("$tag must fit the screen: $bounds", bounds.left >= 0f && bounds.right <= root.right)
        }
        assertTrue(composeRule.onAllNodes(hasText("97.12%"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    private fun boundsOf(text: String) =
        composeRule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `You stands beside my name and does not change the row height`() {
        show()

        val name = boundsOf(aliceText)
        val you = boundsOf("You")
        assertTrue("$you is not beside $name", you.left > name.right && you.top < name.bottom)
        composeRule.onNode(hasText("You") and hasClickAction()).assertHeightIsEqualTo(56.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `You moves under a long name at 320dp with double font`() {
        val long = alice.copy(name = "A Very Long Player Name That Never Fits")
        show(data = PagingData.from(listOf(entry(1, long), entry(2, bob))), fontScale = 2f)

        val name = composeRule.onNodeWithText("A Very Long", substring = true, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val you = boundsOf("You")
        assertTrue("$you is not under $name", you.top >= name.bottom)
        // Карточка кончается в 16 dp от края, внутри ещё 12 dp: ник занимает всё место до них.
        assertEquals(292f, name.right.value, 3f)
    }
}
