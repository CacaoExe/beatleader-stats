package io.github.nahaichukplaton.blstats

import io.github.nahaichukplaton.blstats.core.data.repository.Appearance
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeThemeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `appearance is unknown until the first stored value arrives`() = runTest {
        val viewModel = MainViewModel(FakeThemeRepository())
        assertNull(viewModel.appearance.value)

        advanceUntilIdle()

        assertEquals(Appearance(ThemeChoice.Saber, ButtonShapeChoice.Skewed), viewModel.appearance.value)
    }

    @Test
    fun `stored colours and button shape arrive together`() = runTest {
        val viewModel = MainViewModel(FakeThemeRepository(Appearance(ThemeChoice.Dusk, ButtonShapeChoice.Skewed)))

        advanceUntilIdle()

        assertEquals(Appearance(ThemeChoice.Dusk, ButtonShapeChoice.Skewed), viewModel.appearance.value)
    }

    @Test
    fun `appearance follows the repository`() = runTest {
        val repository = FakeThemeRepository()
        val viewModel = MainViewModel(repository)
        advanceUntilIdle()

        repository.setTheme(ThemeChoice.Dusk)
        repository.setButtonShape(ButtonShapeChoice.Rounded)
        advanceUntilIdle()

        assertEquals(Appearance(ThemeChoice.Dusk, ButtonShapeChoice.Rounded), viewModel.appearance.value)
    }

    @Test
    fun `a link from a notification waits until it is handled`() = runTest {
        val viewModel = MainViewModel(FakeThemeRepository())
        assertNull(viewModel.link.value)

        viewModel.onLink(AppLink.ScoreDetails(42))
        assertEquals(AppLink.ScoreDetails(42), viewModel.link.value)

        viewModel.onLinkHandled()
        assertNull(viewModel.link.value)
    }

    @Test
    fun `a normal launch keeps the pending link`() = runTest {
        val viewModel = MainViewModel(FakeThemeRepository())
        viewModel.onLink(AppLink.ScoreDetails(42))

        viewModel.onLink(null)

        assertEquals(AppLink.ScoreDetails(42), viewModel.link.value)
    }
}
