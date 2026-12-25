package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.feature.compare.domain.ComparePlayersUseCase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Смерть процесса: композиция и модель новые, а `rememberSaveable` и `SavedStateHandle` остались. */
@RunWith(RobolectricTestRunner::class)
class CompareRouteRestoreTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val alice = SampleData.alice
    private val bob = SampleData.bob
    private val players = FakePlayerRepository()
    private val pins = FakePinnedComparisonRepository(PinnedComparison(alice.id, bob.id))
    private val handle = SavedStateHandle()
    private val models = mutableListOf<CompareViewModel>()

    private fun newModel() = CompareViewModel(
        handle,
        players,
        FakeMyProfileRepository(alice.id),
        pins,
        ComparePlayersUseCase(players, FakeScoreRepository()),
        FakeListPreferencesRepository(),
    ) { _, _ -> }.also { models += it }

    private fun shownPair(): Pair<String?, String?> = composeRule.runOnIdle {
        val state = models.last().uiState.value
        (state.playerA as? SlotState.Selected)?.playerId to (state.playerB as? SlotState.Selected)?.playerId
    }

    private fun show(initialPair: Pair<String, String>): StateRestorationTester {
        val tester = StateRestorationTester(composeRule)
        tester.setContent {
            BlStatsTheme {
                CompareRoute(
                    initialPair = initialPair,
                    pickedPlayers = emptyMap(),
                    onPickedPlayerConsumed = {},
                    onPickPlayer = {},
                    onOpenHighlight = { _, _ -> },
                    onOpenProfile = {},
                    viewModel = remember { newModel() },
                    widgetViewModel = remember { CompareWidgetViewModel(pins, FakeWidgetPinner()) },
                )
            }
        }
        return tester
    }

    @Test
    fun `the pair of the route is shown again after the process death`() {
        val carol = alice.copy(id = "76561190000000003", name = "Carol")
        players.setRemotePlayer(carol)
        val tester = show(initialPair = carol.id to bob.id)
        assertEquals(carol.id to bob.id, shownPair())

        tester.emulateSavedInstanceStateRestore()

        assertEquals(2, models.size)
        assertEquals(carol.id to bob.id, shownPair())
    }

    @Test
    fun `the pair of the route does not replace the choice restored after the process death`() {
        val tester = show(initialPair = alice.id to bob.id)
        composeRule.runOnIdle { models.last().onEvent(CompareEvent.SwapPlayers) }
        assertEquals(bob.id to alice.id, shownPair())

        tester.emulateSavedInstanceStateRestore()

        assertEquals(2, models.size)
        assertEquals(bob.id to alice.id, shownPair())
    }
}
