package io.github.nahaichukplaton.blstats.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.data.repository.SortScope
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.feature.compare.CompareEvent
import io.github.nahaichukplaton.blstats.feature.compare.CompareRoute
import io.github.nahaichukplaton.blstats.feature.compare.CompareSlot
import io.github.nahaichukplaton.blstats.feature.compare.CompareViewModel
import io.github.nahaichukplaton.blstats.feature.compare.CompareWidgetViewModel
import io.github.nahaichukplaton.blstats.feature.compare.MapSort
import io.github.nahaichukplaton.blstats.feature.compare.SlotState
import io.github.nahaichukplaton.blstats.feature.compare.domain.ComparePlayersUseCase
import io.github.nahaichukplaton.blstats.feature.profile.navigation.ProfileDestination
import io.github.nahaichukplaton.blstats.feature.profile.navigation.navigateToProfile
import io.github.nahaichukplaton.blstats.widget.FakePinner
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Сравнение с парой в маршруте (виджет, «Compare with me») временное: показывает свою пару, а после «Назад»
 * забывается. Экран здесь настоящий: пару он берёт один раз, и по одним аргументам маршрута ошибку не видно.
 */
@RunWith(RobolectricTestRunner::class)
class CompareLinkNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val names = mapOf("1" to "Alice", "2" to "Bob", "3" to "Carol", "4" to "Dave")
    private val players = FakePlayerRepository(names.map { (id, name) -> SampleData.alice.copy(id = id, name = name) })
    private val scores = FakeScoreRepository(scores = emptyList())
    private val myProfile = FakeMyProfileRepository(initialPlayerId = "1")
    private val preferences = FakeListPreferencesRepository()

    /** Сохранённое состояние моделей по ID записи стека. */
    private val handles = mutableMapOf<String, SavedStateHandle>()

    private lateinit var pinned: FakePinnedComparisonRepository
    private lateinit var navController: NavHostController

    private fun start(pin: PinnedComparison? = null) {
        pinned = FakePinnedComparisonRepository(pin)
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = HomeDestination) {
                composable<HomeDestination> {}
                composable<CompareDestination> { entry -> Compare(entry) }
                composable<ComparePickDestination> {}
                composable<ProfileDestination> {}
            }
        }
    }

    @Composable
    private fun Compare(entry: NavBackStackEntry) {
        CompareRoute(
            initialPair = entry.toRoute<CompareDestination>().pair,
            pickedPlayers = emptyMap(),
            onPickedPlayerConsumed = {},
            onPickPlayer = {},
            onOpenHighlight = { _, _ -> },
            onOpenProfile = {},
            viewModel = viewModel {
                CompareViewModel(
                    savedStateHandle = createSavedStateHandle().also { handles[entry.id] = it },
                    playerRepository = players,
                    myProfileRepository = myProfile,
                    pinnedComparisonRepository = pinned,
                    comparePlayers = ComparePlayersUseCase(players, scores),
                    listPreferences = preferences,
                    comparisonCache = { _, _ -> },
                )
            },
            widgetViewModel = viewModel { CompareWidgetViewModel(pinned, FakePinner()) },
        )
    }

    /** Обычное открытие с «Главной», как в `BlStatsApp`. */
    private fun openFromHome() =
        composeRule.runOnIdle { navController.navigate(CompareDestination()) { launchSingleTop = true } }

    private fun openLink(a: String, b: String) = composeRule.runOnIdle { navController.navigateToCompare(a, b) }

    private fun back() = composeRule.runOnIdle { navController.popBackStack() }

    private fun pick(slot: CompareSlot, playerId: String) =
        composeRule.runOnIdle { currentModel().onEvent(CompareEvent.PlayerPicked(slot, playerId)) }

    /** Модель, которую уже создал открытый экран. */
    private fun currentModel(): CompareViewModel =
        ViewModelProvider(checkNotNull(navController.currentBackStackEntry))[CompareViewModel::class.java]

    private fun currentId(): String? = composeRule.runOnIdle { navController.currentBackStackEntry?.id }

    private fun stack(): List<Any> = composeRule.runOnIdle {
        navController.currentBackStack.value.mapNotNull {
            when {
                it.destination.hasRoute<CompareDestination>() -> it.toRoute<CompareDestination>()
                it.destination.hasRoute<ComparePickDestination>() -> it.toRoute<ComparePickDestination>()
                it.destination.hasRoute<ProfileDestination>() -> it.toRoute<ProfileDestination>()
                else -> null
            }
        }
    }

    /** На экране имена только этих игроков, и стоят они в своих слотах. */
    private fun assertShows(a: String?, b: String?) {
        composeRule.waitForIdle()
        val onScreen = names.filterValues { name ->
            composeRule.onAllNodesWithText(name, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(setOfNotNull(a, b), onScreen.keys)
        val slots = composeRule.runOnIdle { currentModel().uiState.value.let { it.playerA to it.playerB } }
        assertEquals(a to b, slots.first.id() to slots.second.id())
    }

    /** Игроки, которых модель записи восстановит после смерти процесса. */
    private fun savedPlayers(entryId: String?): Set<String> = composeRule.runOnIdle {
        val handle = handles.getValue(checkNotNull(entryId))
        handle.keys().map { handle.get<Any?>(it) }.filterIsInstance<String>().toSet()
    }

    private fun SlotState.id(): String? = (this as? SlotState.Selected)?.playerId

    @Test
    fun `a link opens the compare screen with its pair`() {
        start(pin = PinnedComparison("3", "4"))
        openLink("1", "2")
        assertShows("1", "2")
    }

    @Test
    fun `a link with another pair replaces what an open temporary comparison shows`() {
        start()
        openLink("1", "2")
        val opened = currentId()
        openLink("3", "4")
        assertShows("3", "4")
        assertNotEquals("it must be a new screen", opened, currentId())
        assertEquals(listOf(CompareDestination("3", "4")), stack())
    }

    @Test
    fun `the same link shows its pair again after a player was replaced`() {
        start()
        openLink("1", "2")
        pick(CompareSlot.B, "3")
        assertShows("1", "3")
        openLink("1", "2")
        assertShows("1", "2")
        assertEquals(listOf(CompareDestination("1", "2")), stack())
    }

    @Test
    fun `back from a link returns to the usual comparison with its choice`() {
        start()
        openFromHome()
        pick(CompareSlot.B, "2")
        assertShows("1", "2")
        openLink("3", "4")
        assertShows("3", "4")
        back()
        assertShows("1", "2")
    }

    @Test
    fun `a choice made in a temporary comparison stays out of the usual one`() {
        start()
        openFromHome()
        pick(CompareSlot.B, "2")
        val usual = currentId()
        openLink("3", "4")
        pick(CompareSlot.A, "2")
        assertShows("2", "4")
        back()
        assertShows("1", "2")
        assertEquals(usual, currentId())
        assertEquals("the saved choice must be its own too", setOf("1", "2"), savedPlayers(usual))
    }

    /** Меняет сортировку и «только общие карты» на открытом экране. */
    private fun changeMapOptions(sort: MapSort, onlyCommon: Boolean) = composeRule.runOnIdle {
        currentModel().onEvent(CompareEvent.SortSelected(sort))
        currentModel().onEvent(CompareEvent.OnlyCommonChanged(onlyCommon))
    }

    private fun shownMapOptions(): Pair<MapSort, Boolean> =
        composeRule.runOnIdle { currentModel().uiState.value.let { it.sort to it.onlyCommon } }

    private fun savedMapOptions(): Pair<String?, Boolean?> = composeRule.runOnIdle {
        runBlocking { preferences.sortName(SortScope.CompareMaps).first() to preferences.compareOnlyCommon.first() }
    }

    /** Держит вместе имена полей [CompareDestination] и ключи, по которым модель узнаёт временное сравнение. */
    @Test
    fun `the sort and filter of a temporary comparison are forgotten`() {
        start()
        openFromHome()
        changeMapOptions(MapSort.PpA, onlyCommon = false)
        assertEquals(MapSort.PpA.name to false, savedMapOptions())

        openLink("3", "4")
        assertEquals(MapSort.PpA to false, shownMapOptions())
        changeMapOptions(MapSort.AccuracyDiff, onlyCommon = true)
        assertEquals(MapSort.AccuracyDiff to true, shownMapOptions())
        assertEquals(MapSort.PpA.name to false, savedMapOptions())

        back()
        assertEquals(MapSort.PpA to false, shownMapOptions())
        openLink("3", "4")
        assertEquals(MapSort.PpA to false, shownMapOptions())
    }

    @Test
    fun `a second link over the usual comparison replaces only the temporary one`() {
        start()
        openFromHome()
        pick(CompareSlot.B, "2")
        openLink("3", "4")
        openLink("4", "2")
        assertShows("4", "2")
        assertEquals(listOf(CompareDestination(), CompareDestination("4", "2")), stack())
        back()
        assertShows("1", "2")
    }

    @Test
    fun `a link over the player pick screen keeps the screens below`() {
        start()
        openLink("1", "2")
        composeRule.runOnIdle { navController.navigate(ComparePickDestination("A")) }
        openLink("3", "4")
        assertShows("3", "4")
        assertEquals(
            listOf(CompareDestination("1", "2"), ComparePickDestination("A"), CompareDestination("3", "4")),
            stack(),
        )
    }

    @Test
    fun `a link over a profile keeps the comparison below`() {
        start()
        openLink("1", "2")
        composeRule.runOnIdle { navController.navigateToProfile("3") }
        openLink("1", "3")
        assertShows("1", "3")
        assertEquals(
            listOf(CompareDestination("1", "2"), ProfileDestination("3"), CompareDestination("1", "3")),
            stack(),
        )
        back()
        back()
        assertShows("1", "2")
    }

    @Test
    fun `after back the usual comparison shows the pinned pair`() {
        val pin = PinnedComparison("1", "2")
        start(pin)
        openLink("3", "4")
        assertShows("3", "4")
        back()
        assertEquals(emptyList<Any>(), stack())
        openFromHome()
        assertShows("1", "2")
        assertEquals(pin, runBlocking { pinned.pinned.first() })
    }

    @Test
    fun `after back the usual comparison shows only my profile when nothing is pinned`() {
        start()
        openLink("3", "4")
        back()
        openFromHome()
        assertShows("1", null)
        assertEquals(null, runBlocking { pinned.pinned.first() })
    }

    @Test
    fun `a quick double tap on compare with me leaves one comparison`() {
        start()
        composeRule.runOnIdle { navController.navigateToProfile("2") }
        composeRule.runOnIdle {
            navController.navigateToCompare("1", "2")
            navController.navigateToCompare("1", "2")
        }
        assertShows("1", "2")
        assertEquals(listOf(ProfileDestination("2"), CompareDestination("1", "2")), stack())
        back()
        assertEquals(listOf<Any>(ProfileDestination("2")), stack())
    }
}
