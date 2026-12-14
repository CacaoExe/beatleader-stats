package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.lifecycle.viewModelScope
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.feature.clans.FakeClanRepository
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClanRankingViewModelTest {
    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `ranking is the clan list from the repository`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val viewModel = ClanRankingViewModel(FakeClanRepository(clans = SampleClans.summaries))

        assertEquals(SampleClans.summaries, viewModel.clans.asSnapshot())
        viewModel.viewModelScope.cancel()
    }
}
