package io.github.nahaichukplaton.blstats.feature.compare

import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CompareWidgetViewModelTest {
    private val pinner = FakeWidgetPinner(isSupported = true)

    @AfterEach
    fun tearDown() {
        kotlinx.coroutines.Dispatchers.resetMain()
    }

    private fun kotlinx.coroutines.test.TestScope.viewModel(pinned: PinnedComparison?): CompareWidgetViewModel {
        kotlinx.coroutines.Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return CompareWidgetViewModel(FakePinnedComparisonRepository(pinned), pinner)
    }

    @Test
    fun `adding a widget for a pinned pair opens the compare widget configuration`() = runTest {
        val viewModel = viewModel(PinnedComparison("1", "2"))

        viewModel.addWidget()
        advanceUntilIdle()

        assertEquals(listOf(WidgetKind.Compare), pinner.configurationKinds)
        assertTrue(viewModel.isSupported)
    }

    @Test
    fun `adding a widget does nothing while nothing is pinned`() = runTest {
        val viewModel = viewModel(null)

        viewModel.addWidget()
        advanceUntilIdle()

        assertTrue(pinner.configurationKinds.isEmpty())
    }

    @Test
    fun `a refusal of the launcher is passed on`() = runTest {
        val viewModel = viewModel(PinnedComparison("1", "2"))

        pinner.refused.value = true

        assertTrue(viewModel.pinRefused.value)
    }
}
