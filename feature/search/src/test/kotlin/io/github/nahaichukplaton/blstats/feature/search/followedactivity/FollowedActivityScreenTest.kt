package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.feature.search.PreviewPlayers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class FollowedActivityScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = Instant.parse("2026-12-01T15:00:00Z")
    private val owner = FollowedOwner.Pinned(PreviewPlayers.all.first().id)
    private val events = mutableListOf<FollowedActivityEvent>()
    private val openedScores = mutableListOf<Long>()
    private val openedPlayers = mutableListOf<String>()

    private fun show(state: FollowedActivityUiState) {
        // Бесконечная анимация шиммера и полосы прогресса не даёт часам остановиться сама.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                FollowedActivityScreen(
                    state = state,
                    onEvent = { events += it },
                    onPlayerClick = { openedPlayers += it },
                    onScoreClick = { openedScores += it },
                    onFindPlayer = {},
                    now = now,
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun count(tag: String) = composeRule.onAllNodesWithTag(tag)

    private val feed = PreviewFollowedActivity.feed
    private val loadedScores = FollowedTabState<FollowedScore>(items = feed, hasRefreshed = true)

    @Test
    fun `an empty list that is loading shows skeletons and the indeterminate bar`() {
        show(
            FollowedActivityUiState(
                owner = owner,
                scores = FollowedTabState(isLoading = true),
            ),
        )

        count(SkeletonTag).assertCountEquals(1)
        count(ProgressBarTag).assertCountEquals(1)
    }

    @Test
    fun `loading progress is shown as text`() {
        show(
            FollowedActivityUiState(
                owner = owner,
                scores = loadedScores.copy(
                    isLoading = true,
                    progress = FollowedLoadProgress(loaded = 2, failed = 1, total = 5),
                ),
            ),
        )

        composeRule.onNodeWithText("Loaded 3 of 5").assertIsDisplayed()
        count(SkeletonTag).assertCountEquals(0)
    }

    @Test
    fun `the bar disappears when the refresh is done`() {
        show(FollowedActivityUiState(owner = owner, scores = loadedScores))

        count(ProgressBarTag).assertCountEquals(0)
        count(SkeletonTag).assertCountEquals(0)
    }

    @Test
    fun `the switch sends the selected tab`() {
        show(FollowedActivityUiState(owner = owner, scores = loadedScores))

        composeRule.onNodeWithText("Ranking").performClick()

        val expected = FollowedActivityEvent.TabSelected(FollowedActivityTab.Ranking)
        assertEquals(listOf<FollowedActivityEvent>(expected), events)
    }

    @Test
    fun `tapping a score opens its details`() {
        show(FollowedActivityUiState(owner = owner, scores = loadedScores))

        composeRule.onAllNodesWithText("Preview Song", substring = true)[0].performClick()

        assertEquals(listOf(feed.first().score.id), openedScores)
    }

    @Test
    fun `tapping an author opens the profile`() {
        show(FollowedActivityUiState(owner = owner, scores = loadedScores))

        composeRule.onAllNodesWithText(feed.first().player.name)[0].performClick()

        assertEquals(listOf(feed.first().player.id), openedPlayers)
    }

    @Test
    fun `the author header is a button at least 48dp tall`() {
        show(FollowedActivityUiState(owner = owner, scores = loadedScores))

        val header = composeRule.onAllNodes(hasClickAction() and hasText(feed.first().player.name))[0]

        header.assertHeightIsAtLeast(48.dp)
        header.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        header.performClick()
        assertEquals(listOf(feed.first().player.id), openedPlayers)
    }

    @Test
    fun `a group of one author has a single header and shows the time`() {
        val first = feed.first()
        val second = first.copy(score = first.score.copy(id = 2, postedAt = first.score.postedAt.minusSeconds(86_400)))
        val otherPlayer = FollowedPlayer("other", "OtherPlayer", null, mutual = false)
        val third = FollowedScore(first.score.copy(id = 3, playerId = "other"), otherPlayer)
        show(
            FollowedActivityUiState(
                owner = owner,
                scores = FollowedTabState(items = listOf(first, second, third), hasRefreshed = true),
            ),
        )

        composeRule.onAllNodesWithText(first.player.name).assertCountEquals(1)
        // Заголовок показывает время свежего скора, подпись второй карточки — её собственное.
        composeRule.onAllNodesWithText("· 3h ago").assertCountEquals(1)
        composeRule.onAllNodesWithText("1d ago").assertCountEquals(1)
    }

    @Test
    fun `tapping a ranking row opens the profile`() {
        val player = PreviewPlayers.all.last()
        show(
            FollowedActivityUiState(
                owner = owner,
                tab = FollowedActivityTab.Ranking,
                ranking = FollowedTabState(
                    items = PreviewPlayers.all,
                    hasRefreshed = true,
                    progress = FollowedLoadProgress(3, 0, 3),
                ),
            ),
        )

        composeRule.onNodeWithText(player.name).performClick()

        assertEquals(listOf(player.id), openedPlayers)
    }

    @Test
    fun `without a pinned profile the screen asks to pin one`() {
        show(FollowedActivityUiState(owner = FollowedOwner.NotPinned))

        composeRule.onNodeWithText("Pin a profile").assertIsDisplayed()
    }

    @Test
    fun `a finished load that found scores does not flash the empty state before the list arrives`() {
        show(
            FollowedActivityUiState(
                owner = owner,
                scores = FollowedTabState(
                    hasRefreshed = true,
                    progress = FollowedLoadProgress(loaded = 2, failed = 0, total = 2),
                ),
            ),
        )

        composeRule.onAllNodesWithText("No recent scores").assertCountEquals(0)
        composeRule.onAllNodesWithText("You do not follow anyone yet").assertCountEquals(0)
    }

    @Test
    fun `a finished load with no subscriptions shows the empty state`() {
        show(
            FollowedActivityUiState(
                owner = owner,
                scores = FollowedTabState(
                    hasRefreshed = true,
                    progress = FollowedLoadProgress(loaded = 0, failed = 0, total = 0),
                ),
            ),
        )

        composeRule.onNodeWithText("You do not follow anyone yet").assertIsDisplayed()
    }

    @Test
    fun `the feed keeps its scroll position when the tab is switched and back`() {
        val many = (1L..20L).map { id ->
            val player = FollowedPlayer("p$id", "Author$id", null, mutual = false)
            FollowedScore(feed.first().score.copy(id = id, playerId = player.id), player)
        }
        var state by mutableStateOf(
            FollowedActivityUiState(owner = owner, scores = FollowedTabState(items = many, hasRefreshed = true)),
        )
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                FollowedActivityScreen(
                    state = state,
                    onEvent = {},
                    onPlayerClick = {},
                    onScoreClick = {},
                    onFindPlayer = {},
                    now = now,
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNode(hasScrollAction()).performScrollToIndex(20)
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onAllNodesWithText("Author1").assertCountEquals(0)

        state = state.copy(tab = FollowedActivityTab.Ranking)
        composeRule.mainClock.advanceTimeByFrame()
        state = state.copy(tab = FollowedActivityTab.Scores)
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onAllNodesWithText("Author1").assertCountEquals(0)
    }

    @Test
    fun `an error with an empty list offers a retry`() {
        show(
            FollowedActivityUiState(
                owner = owner,
                scores = FollowedTabState(
                    hasRefreshed = true,
                    error = io.github.nahaichukplaton.blstats.core.model.DataError.Network,
                ),
            ),
        )

        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<FollowedActivityEvent>(FollowedActivityEvent.Refresh), events)
    }
}
