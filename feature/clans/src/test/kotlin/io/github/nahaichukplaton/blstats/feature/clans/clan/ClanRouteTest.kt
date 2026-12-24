package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.ClanMapSort
import io.github.nahaichukplaton.blstats.core.model.ClanMemberSort
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.feature.clans.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import io.github.nahaichukplaton.blstats.feature.clans.navigation.ClanDestination
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class ClanRouteTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    @Test
    fun `lists of a closed tab are not requested`() {
        val repository = FakeClanRepository(
            details = listOf(SampleClans.ukrDetails),
            members = SampleClans.members,
            maps = SampleClans.maps,
        )
        val viewModel = ClanViewModel(
            SavedStateHandle(mapOf(ClanDestination.ARG_TAG to "UKR")),
            repository,
            FakeListPreferencesRepository(),
        )
        composeRule.setContent {
            BlStatsTheme {
                ClanRoute(onOpenPlayer = {}, onOpenMapLeaderboard = {}, viewModel = viewModel)
            }
        }

        composeRule.onNodeWithText("Members").assertExists()
        assertEquals(listOf(ClanMemberSort.Pp), repository.memberSorts)
        assertEquals(emptyList<ClanMapSort>(), repository.mapSorts)

        composeRule.onNodeWithText("Maps").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(ClanMapSort.CapturedFirst), repository.mapSorts)
        assertEquals(listOf(ClanMemberSort.Pp), repository.memberSorts)
    }
}
