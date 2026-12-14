package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.background.FakeWidgetController
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeThemeRepository
import io.github.nahaichukplaton.blstats.feature.compare.domain.ComparePlayersUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CompareWidgetConfigViewModelTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alice = SampleData.alice
    private val bob = SampleData.bob
    private val store = testCompareConfigStore()
    private val widget = FakeWidgetController(present = true)
    private val checks = FakeCheckRequester()
    private val pinner = FakePinner()
    private val sizes = FakeWidgetSizeSource()
    private val myProfile = FakeMyProfileRepository(alice.id)
    private val players = FakePlayerRepository(listOf(alice, bob))
    private val scores = FakeScoreRepository()
    private val images = CountingImageSource()
    private val pins = FakePinnedComparisonRepository(PinnedComparison(alice.id, bob.id))

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(widgetId: Int? = 7) = CompareWidgetConfigViewModel(
        savedState = SavedStateHandle(
            if (widgetId == null) emptyMap() else mapOf(AppWidgetManager.EXTRA_APPWIDGET_ID to widgetId),
        ),
        context = context,
        configs = store,
        data = CompareWidgetData(
            pinned = pins,
            myProfile = myProfile,
            players = players,
            scores = scores,
            comparison = ComparePlayersUseCase(players, scores),
            configs = testConfigStore(),
            signal = CompareCacheSignal(),
        ),
        pinned = pins,
        myProfile = myProfile,
        players = players,
        scores = scores,
        theme = FakeThemeRepository(),
        widget = widget,
        checks = checks,
        pinner = pinner,
        sizes = sizes,
        modelBuilder = CompareWidgetModelBuilder(context, images, MutableTestClock()),
        clock = MutableTestClock(),
    )

    @Test
    fun `an existing widget starts from its saved config`() = runTest {
        val saved = CompareWidgetConfig(showWins = false, textSize = WidgetTextSize.Large)
        store.save(7, saved)

        assertEquals(saved, viewModel().uiState.value.config)
    }

    @Test
    fun `a widget without a config starts from the defaults and a new widget is flagged`() = runTest {
        assertEquals(CompareWidgetConfig(), viewModel().uiState.value.config)
        assertFalse(viewModel().uiState.value.isNewWidget)
        assertTrue(viewModel(widgetId = null).uiState.value.isNewWidget)
    }

    @Test
    fun `the preview shows the pinned pair and loads its profiles`() = runTest {
        val vm = viewModel()

        val state = vm.uiState.value.state as CompareWidgetState.Ready

        assertEquals("Alice", state.a.name)
        assertEquals("Bob", state.b.name)
        // The pair has never been refreshed by the background check: the preview shows "now".
        assertEquals(MutableTestClock().now, state.updatedAt)
    }

    @Test
    fun `the preview model is the one the widget builds and its images are not reloaded for an opacity change`() =
        runTest {
            val vm = viewModel()

            val model = checkNotNull(vm.uiState.value.previewModel)

            assertEquals(vm.uiState.value.state, model.state)
            assertNotNull("the avatars are placeholders at least", model.images.avatarA)
            val loads = images.requests.size

            vm.onEvent(CompareWidgetConfigEvent.ConfigChanged(CompareWidgetConfig(backgroundOpacity = 0.5f)))

            assertEquals(0.5f, checkNotNull(vm.uiState.value.previewModel).config.backgroundOpacity)
            assertEquals("an opacity change must not reload the images", loads, images.requests.size)
        }

    @Test
    fun `an edit during a slow image load renders at once and does not cancel the load`() = runTest {
        val gate = CompletableDeferred<Unit>()
        images.gate = gate
        val vm = viewModel()

        val first = checkNotNull(vm.uiState.value.previewModel)
        assertNull("the preview shows up without waiting for the images", first.images.avatarA)
        val started = images.requests.size
        assertTrue("the load has started", started > 0)

        vm.onEvent(CompareWidgetConfigEvent.ConfigChanged(CompareWidgetConfig(backgroundOpacity = 0.5f)))

        assertEquals(0.5f, checkNotNull(vm.uiState.value.previewModel).config.backgroundOpacity)
        assertEquals("the edit must not restart the load", started, images.requests.size)

        gate.complete(Unit)

        val loaded = checkNotNull(vm.uiState.value.previewModel)
        assertNotNull(loaded.images.avatarA)
        assertEquals("the edit made while loading is kept", 0.5f, loaded.config.backgroundOpacity)
        assertEquals("no load was cancelled", started, images.finished)
    }

    @Test
    fun `nothing pinned shows the prompt state`() = runTest {
        pins.unpin()

        assertEquals(CompareWidgetState.NoPin, viewModel().uiState.value.state)
    }

    @Test
    fun `changes update the state and are sanitized`() = runTest {
        val vm = viewModel()

        vm.onEvent(CompareWidgetConfigEvent.ConfigChanged(CompareWidgetConfig(backgroundOpacity = 4f)))

        assertEquals(1f, vm.uiState.value.config?.backgroundOpacity)
    }

    @Test
    fun `done on an existing widget saves, redraws and finishes`() = runTest {
        store.save(7, CompareWidgetConfig())
        val vm = viewModel()
        val custom = CompareWidgetConfig(showAvatars = false)
        vm.onEvent(CompareWidgetConfigEvent.ConfigChanged(custom))

        vm.onEvent(CompareWidgetConfigEvent.Done)

        assertEquals(custom, store.get(7))
        assertEquals(1, widget.updates)
        assertEquals(WidgetConfigEffect.Finish(saved = true), vm.effect.first())
        // The widget was configured before: no hurry for a check.
        assertEquals(0, checks.requests)
    }

    @Test
    fun `done on a widget without a saved config asks for a check`() = runTest {
        val vm = viewModel()

        vm.onEvent(CompareWidgetConfigEvent.Done)

        assertEquals(1, checks.requests)
    }

    @Test
    fun `done on a new widget keeps the config pending and asks to pin a compare widget`() = runTest {
        val vm = viewModel(widgetId = null)
        val custom = CompareWidgetConfig(showNames = false)
        vm.onEvent(CompareWidgetConfigEvent.ConfigChanged(custom))

        vm.onEvent(CompareWidgetConfigEvent.Done)

        assertEquals(custom, store.pending())
        assertEquals(listOf(WidgetKind.Compare), pinner.kinds)
        assertEquals(WidgetConfigEffect.Finish(saved = true), vm.effect.first())
    }

    @Test
    fun `cancel finishes without saving`() = runTest {
        val vm = viewModel()

        vm.onEvent(CompareWidgetConfigEvent.Cancel)

        assertEquals(WidgetConfigEffect.Finish(saved = false), vm.effect.first())
        assertNull(store.get(7))
    }

    @Test
    fun `the preview size choice changes only the preview size`() = runTest {
        val vm = viewModel()
        val wide = WidgetPreviewChoice.Preset(WidgetPreviewSize.entries.first { it.size.width > 300.dp })

        vm.onEvent(CompareWidgetConfigEvent.PreviewSizeSelected(wide))

        assertEquals(wide.size.size, vm.uiState.value.previewSize)
    }
}
