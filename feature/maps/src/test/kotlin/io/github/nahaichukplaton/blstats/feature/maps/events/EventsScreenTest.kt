package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.height
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeEventRepository
import io.github.nahaichukplaton.blstats.feature.maps.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.maps.assertNotCut
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Список событий на настоящей ViewModel; Hilt заменён готовой ViewModel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp")
class EventsScreenTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val now = Instant.parse("2026-12-10T12:00:00Z")
    private val sample = SampleData.events.first()
    private val opened = mutableListOf<BeatLeaderEvent>()

    private fun start(repository: FakeEventRepository, fontScale: Float = 1f) {
        val viewModel = EventsViewModel(repository, Clock.fixed(now, ZoneOffset.UTC))
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme { EventsRoute(onOpenEvent = { opened += it }, viewModel = viewModel) }
            }
        }
        composeRule.waitForIdle()
    }

    private fun texts(text: String) = composeRule.onAllNodesWithText(text, substring = true, useUnmergedTree = true)

    @Test
    fun `cards tell the date, the players and the leader`() {
        val events = listOf(
            sample.copy(id = 4, name = "Running", endsAt = Instant.parse("2027-01-05T12:00:00Z"), playerCount = 2664),
            sample.copy(id = 3, name = "Over", endsAt = Instant.parse("2026-11-07T12:00:00Z"), playerCount = 1),
            sample.copy(id = 2, name = "No date", endsAt = null, playerCount = 0, leader = null),
        )
        start(FakeEventRepository(events))

        texts("Ends Jan 5, 2027").assertCountEquals(1)
        texts("2,664 players").assertCountEquals(1)
        texts("Ended Nov 7").assertCountEquals(1)
        texts("1 player").assertCountEquals(1)
        texts("0 players").assertCountEquals(1)
        texts("End").assertCountEquals(2)
        texts("Leader: ${sample.leader?.name}").assertCountEquals(2)

        composeRule.onNodeWithText("Over").performClick()
        assertEquals(listOf(events[1]), opened)
    }

    @Test
    fun `a leader is not shown next to zero players`() {
        start(FakeEventRepository(listOf(sample.copy(playerCount = 0))))

        texts("Leader:").assertCountEquals(1)
        texts("0 players").assertCountEquals(0)
    }

    @Test
    fun `error offers a retry`() {
        start(FakeEventRepository().apply { error = DataError.Network })

        composeRule.onNodeWithText("Retry").assertIsDisplayed()
    }

    @Test
    fun `no events say so`() {
        start(FakeEventRepository(events = emptyList()))

        composeRule.onNodeWithText("No events yet").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun `nothing is cut on a narrow screen with a large font`() {
        val event = sample.copy(
            name = "Building Blocks 2024 - Voting",
            endsAt = Instant.parse("2025-11-27T12:00:00Z"),
            playerCount = 2664,
            leader = sample.leader?.copy(name = "dsquared16384"),
        )
        start(FakeEventRepository(listOf(event)), fontScale = 2f)

        listOf(event.name, "Ended Nov 27, 2025", "2,664 players", "Leader: dsquared16384")
            .forEach { composeRule.assertNotCut(it) }
    }

    @Test
    @Config(qualifiers = "w851dp-h393dp")
    fun `last event is reachable in landscape with a large font`() {
        start(FakeEventRepository((1..9).map { sample.copy(id = it, name = "Event $it") }), fontScale = 2f)

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Event 9"))

        composeRule.onNodeWithText("Event 9").assertIsDisplayed()
    }

    @Test
    fun `skeletons are as high as the rows and their text starts at the same place`() {
        composeRule.setContent {
            BlStatsTheme {
                Column {
                    val shimmer = rememberShimmer()
                    EventRow(sample, now, {}, Modifier.testTag("event"))
                    EventRowSkeleton(shimmer, Modifier.testTag("event-skeleton"))
                    ParticipantRow(
                        SampleData.eventParticipants.first(),
                        EventScoreUnit.Pp,
                        {},
                        Modifier.testTag("player"),
                    )
                    ParticipantRowSkeleton(shimmer, Modifier.testTag("player-skeleton"))
                }
            }
        }

        listOf("event", "player").forEach { tag ->
            val row = composeRule.onNodeWithTag(tag).getBoundsInRoot().height
            assertEquals(row.value, composeRule.onNodeWithTag("$tag-skeleton").getBoundsInRoot().height.value, 1f)
        }
        val lines = composeRule.onAllNodesWithTag(RowLinesTag, useUnmergedTree = true).assertCountEquals(4)
        val starts = (0..3).map { lines[it].getBoundsInRoot().left.value }
        assertEquals(starts[0], starts[1], 1f)
        assertEquals(starts[2], starts[3], 1f)
    }
}
