package io.github.nahaichukplaton.blstats.feature.highlights

import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.PreviewWindow
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePreviewRepository
import io.github.nahaichukplaton.blstats.feature.highlights.navigation.HighlightDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

private const val SCORE_ID = 77L

@OptIn(ExperimentalCoroutinesApi::class)
class HighlightViewModelTest {
    private val map = SampleData.maps.first()
    private val highlight = ReplayHighlight(
        url = "https://replay.beatleader.com/?scoreId=77&time=42000",
        stopAt = 52.seconds,
    )

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(
        previews: FakePreviewRepository = FakePreviewRepository(),
        mapHash: String = map.hash,
    ): HighlightViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return HighlightViewModel(
            SavedStateHandle(
                mapOf(
                    HighlightDestination.ARG_SCORE_ID to SCORE_ID,
                    HighlightDestination.ARG_MAP_HASH to mapHash,
                ),
            ),
            previews,
        )
    }

    private fun TestScope.openedReplay(): HighlightViewModel = viewModel().also { runCurrent() }

    @Test
    fun `starts by looking up the preview point`() = runTest {
        val viewModel = viewModel()

        assertEquals(HighlightUiState(ReplayState.Preparing), viewModel.uiState.value)
    }

    @Test
    fun `replay opens by itself at the preview point`() = runTest {
        val viewModel = openedReplay()

        assertEquals(ReplayState.Open(highlight), viewModel.uiState.value.replay)
    }

    @Test
    fun `map missing on BeatSaver leaves the replay unavailable`() = runTest {
        val viewModel = viewModel(mapHash = "0000")
        runCurrent()

        assertEquals(ReplayState.Unavailable(DataError.NotFound), viewModel.uiState.value.replay)
    }

    @Test
    fun `retry opens the replay after a failure`() = runTest {
        val previews = FakePreviewRepository().apply { error = DataError.Network }
        val viewModel = viewModel(previews)
        runCurrent()

        assertEquals(ReplayState.Unavailable(DataError.Network), viewModel.uiState.value.replay)

        previews.error = null
        viewModel.onEvent(HighlightEvent.Retry)

        assertEquals(ReplayState.Preparing, viewModel.uiState.value.replay)

        runCurrent()

        assertEquals(ReplayState.Open(highlight), viewModel.uiState.value.replay)
    }

    @Test
    fun `replay goes from loading to playing to the end of the window`() = runTest {
        val viewModel = openedReplay()

        viewModel.onEvent(HighlightEvent.ReplayStarted)

        assertEquals(ReplayState.Open(highlight, phase = ReplayPhase.Playing), viewModel.uiState.value.replay)

        viewModel.onEvent(HighlightEvent.ReplayWindowEnded)

        assertEquals(ReplayState.Open(highlight, phase = ReplayPhase.WindowEnded), viewModel.uiState.value.replay)
    }

    @Test
    fun `viewer notifications are ignored before the replay is open`() = runTest {
        val viewModel = viewModel()

        viewModel.onEvent(HighlightEvent.ReplayStarted)

        assertEquals(ReplayState.Preparing, viewModel.uiState.value.replay)
    }

    @Test
    fun `repeat reloads the viewer`() = runTest {
        val viewModel = openedReplay()
        viewModel.onEvent(HighlightEvent.ReplayStarted)
        viewModel.onEvent(HighlightEvent.ReplayWindowEnded)

        viewModel.onEvent(HighlightEvent.RepeatReplay)

        assertEquals(
            ReplayState.Open(highlight, session = 1, phase = ReplayPhase.Loading),
            viewModel.uiState.value.replay,
        )
    }

    @Test
    fun `watching in full keeps the same viewer session`() = runTest {
        val viewModel = openedReplay()
        viewModel.onEvent(HighlightEvent.ReplayStarted)
        viewModel.onEvent(HighlightEvent.ReplayWindowEnded)

        viewModel.onEvent(HighlightEvent.WatchFullReplay)

        assertEquals(ReplayState.Open(highlight, phase = ReplayPhase.Full), viewModel.uiState.value.replay)
    }

    @Test
    fun `window end is ignored once the user watches in full`() = runTest {
        val viewModel = openedReplay()
        viewModel.onEvent(HighlightEvent.ReplayStarted)
        viewModel.onEvent(HighlightEvent.WatchFullReplay)

        viewModel.onEvent(HighlightEvent.ReplayWindowEnded)

        assertEquals(ReplayState.Open(highlight, phase = ReplayPhase.Full), viewModel.uiState.value.replay)
    }

    @Test
    fun `reloaded page restarts the preview window from any phase`() = runTest {
        val viewModel = openedReplay()
        val loading = ReplayState.Open(highlight, phase = ReplayPhase.Loading)

        viewModel.onEvent(HighlightEvent.PageReloaded)
        assertEquals(loading, viewModel.uiState.value.replay)

        viewModel.onEvent(HighlightEvent.ReplayStarted)
        viewModel.onEvent(HighlightEvent.PageReloaded)
        assertEquals(loading, viewModel.uiState.value.replay)

        viewModel.onEvent(HighlightEvent.ReplayStarted)
        viewModel.onEvent(HighlightEvent.ReplayWindowEnded)
        viewModel.onEvent(HighlightEvent.PageReloaded)
        assertEquals(loading, viewModel.uiState.value.replay)
    }

    @Test
    fun `reloaded page keeps watching in full`() = runTest {
        val viewModel = openedReplay()
        viewModel.onEvent(HighlightEvent.ReplayStarted)
        viewModel.onEvent(HighlightEvent.WatchFullReplay)

        viewModel.onEvent(HighlightEvent.PageReloaded)

        assertEquals(ReplayState.Open(highlight, phase = ReplayPhase.Full), viewModel.uiState.value.replay)
    }

    @Test
    fun `zero preview duration gives a ten second replay fragment`() = runTest {
        val zero = PreviewWindow(start = 12.seconds, duration = 0.seconds)
        val viewModel = viewModel(previews = FakePreviewRepository(mapOf(map.hash to zero)))
        runCurrent()

        val open = viewModel.uiState.value.replay as ReplayState.Open
        assertEquals(22.seconds, open.highlight.stopAt)
    }

    @Test
    fun `window starting at zero opens the replay at time zero`() = runTest {
        val zero = PreviewWindow(start = 0.seconds, duration = 10.seconds)
        val viewModel = viewModel(previews = FakePreviewRepository(mapOf(map.hash to zero)))
        runCurrent()

        val open = viewModel.uiState.value.replay as ReplayState.Open
        assertEquals("https://replay.beatleader.com/?scoreId=77&time=0", open.highlight.url)
    }
}
