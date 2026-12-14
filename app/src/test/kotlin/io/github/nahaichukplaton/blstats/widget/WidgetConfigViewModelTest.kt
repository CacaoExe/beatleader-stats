package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.background.FakeWidgetController
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeFollowedActivityRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeThemeRepository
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
class WidgetConfigViewModelTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alice = SampleData.alice
    private val bob = SampleData.bob
    private val store = testConfigStore()
    private val widget = FakeWidgetController(present = true)
    private val checks = FakeCheckRequester()
    private val pinner = FakePinner()
    private val sizes = FakeWidgetSizeSource()
    private val myProfile = FakeMyProfileRepository(alice.id)
    private val followed = FakeFollowedActivityRepository()
    private val players = FakePlayerRepository()
    private val scores = RecordingLatestScores()
    private val images = CountingImageSource()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(widgetId: Int? = 7) = WidgetConfigViewModel(
        savedState = SavedStateHandle(
            if (widgetId == null) emptyMap() else mapOf(AppWidgetManager.EXTRA_APPWIDGET_ID to widgetId),
        ),
        context = context,
        configs = store,
        myProfile = myProfile,
        players = players,
        followed = followed,
        scores = scores,
        theme = FakeThemeRepository(),
        widget = widget,
        checks = checks,
        pinner = pinner,
        sizes = sizes,
        modelBuilder = WidgetModelBuilder(context, images, MutableTestClock()),
        clock = MutableTestClock(),
    )

    @Test
    fun `an existing widget starts from its saved config`() = runTest {
        val saved = WidgetConfig(showCountry = false, textSize = WidgetTextSize.Large)
        store.save(7, saved)

        assertEquals(saved, viewModel().uiState.value.config)
    }

    @Test
    fun `a widget without a config starts from the defaults and a new widget is flagged`() = runTest {
        assertEquals(WidgetConfig(), viewModel().uiState.value.config)
        assertFalse(viewModel().uiState.value.isNewWidget)
        assertTrue(viewModel(widgetId = null).uiState.value.isNewWidget)
    }

    @Test
    fun `changes update the state and the preview profile`() = runTest {
        players.refreshPlayer(alice.id)
        players.refreshPlayer(bob.id)
        val vm = viewModel()
        assertEquals("Alice", (vm.uiState.value.profile as WidgetState.Profile).name)

        vm.onEvent(WidgetConfigEvent.ConfigChanged(WidgetConfig(playerId = bob.id, showName = false)))

        assertEquals(bob.id, vm.uiState.value.config?.playerId)
        assertEquals("Bob", (vm.uiState.value.profile as WidgetState.Profile).name)
    }

    @Test
    fun `the picker offers the followed players but not me`() = runTest {
        // Как на экранах Following и Compare: подписки идут с сервера, кэш рейтинга подписок пуст.
        players.remoteFollowing[alice.id] = listOf(
            FollowedPlayer(alice.id, "Alice", alice.avatarUrl, mutual = false),
            FollowedPlayer(bob.id, "Bob", bob.avatarUrl, mutual = true),
        )

        val options = viewModel().uiState.value.players

        assertEquals(listOf(WidgetPlayerOption(bob.id, "Bob", bob.avatarUrl)), options)
        assertEquals(listOf(alice.id), players.followingRequests)
    }

    @Test
    fun `changing my profile asks for the new owner's following and drops the old list`() = runTest {
        players.remoteFollowing[alice.id] = listOf(FollowedPlayer(bob.id, "Bob", bob.avatarUrl, mutual = true))
        players.remoteFollowing[bob.id] = listOf(FollowedPlayer(alice.id, "Alice", alice.avatarUrl, mutual = true))
        val vm = viewModel()
        assertEquals(listOf(WidgetPlayerOption(bob.id, "Bob", bob.avatarUrl)), vm.uiState.value.players)

        myProfile.setMyPlayerId(bob.id)

        assertEquals(listOf(WidgetPlayerOption(alice.id, "Alice", alice.avatarUrl)), vm.uiState.value.players)
        assertEquals(listOf(alice.id, bob.id), players.followingRequests)
    }

    @Test
    fun `an empty answer from the server is not replaced by the cached ranking`() = runTest {
        followed.setRanking(alice.id, listOf(alice, bob))

        val options = viewModel().uiState.value.players

        assertEquals(emptyList<WidgetPlayerOption>(), options)
        assertEquals(listOf(alice.id), players.followingRequests)
    }

    @Test
    fun `offline the picker falls back to the cached followed players`() = runTest {
        followed.setRanking(alice.id, listOf(alice, bob))
        players.error = DataError.Network

        val options = viewModel().uiState.value.players

        assertEquals(listOf(WidgetPlayerOption(bob.id, "Bob", bob.avatarUrl)), options)
    }

    @Test
    fun `done saves the config, redraws the widgets and finishes with ok`() = runTest {
        val vm = viewModel()
        val chosen = WidgetConfig(showAvatar = false)
        vm.onEvent(WidgetConfigEvent.ConfigChanged(chosen))

        vm.onEvent(WidgetConfigEvent.Done)

        assertEquals(chosen, store.get(7))
        assertEquals(1, widget.updates)
        assertEquals(WidgetConfigEffect.Finish(saved = true), vm.effect.first())
    }

    @Test
    fun `choosing another player asks for a check, keeping the same one does not`() = runTest {
        store.save(7, WidgetConfig())
        val same = viewModel()
        same.onEvent(WidgetConfigEvent.ConfigChanged(WidgetConfig(showName = false)))
        same.onEvent(WidgetConfigEvent.Done)
        assertEquals(0, checks.requests)

        val other = viewModel()
        other.onEvent(WidgetConfigEvent.ConfigChanged(WidgetConfig(playerId = bob.id)))
        other.onEvent(WidgetConfigEvent.Done)
        assertEquals(1, checks.requests)
    }

    @Test
    fun `cancel finishes without saving`() = runTest {
        val vm = viewModel()
        vm.onEvent(WidgetConfigEvent.ConfigChanged(WidgetConfig(showAvatar = false)))

        vm.onEvent(WidgetConfigEvent.Cancel)

        assertEquals(WidgetConfigEffect.Finish(saved = false), vm.effect.first())
        assertNull(store.get(7))
        assertEquals(0, widget.updates)
    }

    @Test
    fun `a new widget saves a pending config and asks the launcher to pin`() = runTest {
        val vm = viewModel(widgetId = null)
        val chosen = WidgetConfig(showAvatar = false)
        vm.onEvent(WidgetConfigEvent.ConfigChanged(chosen))

        vm.onEvent(WidgetConfigEvent.Done)

        assertEquals(1, pinner.requests)
        assertEquals(WidgetConfigEffect.Finish(saved = true), vm.effect.first())
        // The widget that arrives next takes the pending config.
        assertTrue(store.adoptPending(11))
        assertEquals(chosen, store.get(11))
    }

    @Test
    fun `a freshly pinned widget without a config starts from the pending one`() = runTest {
        val pending = WidgetConfig(showAvatar = false, textSize = WidgetTextSize.Small)
        store.savePending(pending)

        val vm = viewModel(widgetId = 7)
        assertEquals(pending, vm.uiState.value.config)
        vm.onEvent(WidgetConfigEvent.Done)

        assertEquals(pending, store.get(7))
        assertNull(store.pending())
    }

    @Test
    fun `reconfiguring a widget with its own config ignores the pending one`() = runTest {
        val own = WidgetConfig(showCountry = false)
        store.save(7, own)
        store.savePending(WidgetConfig(showAvatar = false))

        assertEquals(own, viewModel(widgetId = 7).uiState.value.config)
    }

    @Test
    fun `a second done while saving is ignored`() = runTest {
        val vm = viewModel(widgetId = null)
        assertFalse(vm.uiState.value.isSaving)

        vm.onEvent(WidgetConfigEvent.Done)
        vm.onEvent(WidgetConfigEvent.Done)

        assertTrue(vm.uiState.value.isSaving)
        assertEquals(1, pinner.requests)
    }

    @Test
    fun `the last score is requested only when the widget shows it`() = runTest {
        val vm = viewModel()
        assertEquals(emptyList<String>(), scores.latestRequests)

        vm.onEvent(WidgetConfigEvent.ConfigChanged(WidgetConfig(showLastScore = true)))

        assertEquals(listOf(alice.id), scores.latestRequests)
    }

    @Test
    fun `choosing a size changes the preview size and can return to the current one`() = runTest {
        sizes.bounds = WidgetBounds(minWidthDp = 196, maxWidthDp = 196, minHeightDp = 93, maxHeightDp = 93)
        val vm = viewModel()

        vm.onEvent(WidgetConfigEvent.PreviewSizeSelected(WidgetPreviewChoice.Preset(WidgetPreviewSize.Wide)))
        assertEquals(WidgetPreviewSize.Wide.size, vm.uiState.value.previewSize)

        vm.onEvent(WidgetConfigEvent.PreviewSizeSelected(WidgetPreviewChoice.Current))
        assertEquals(DpSize(196.dp, 93.dp), vm.uiState.value.previewSize)
    }

    @Test
    fun `the current size follows the orientation the screen opened in`() = runTest {
        sizes.bounds = WidgetBounds(minWidthDp = 100, maxWidthDp = 300, minHeightDp = 90, maxHeightDp = 200)

        sizes.landscape = false
        assertEquals(DpSize(100.dp, 200.dp), viewModel().uiState.value.previewSize)

        sizes.landscape = true
        assertEquals(DpSize(300.dp, 90.dp), viewModel().uiState.value.previewSize)
    }

    @Test
    fun `the chosen preview size is not part of the saved config`() = runTest {
        val vm = viewModel()
        vm.onEvent(WidgetConfigEvent.PreviewSizeSelected(WidgetPreviewChoice.Preset(WidgetPreviewSize.Small)))

        vm.onEvent(WidgetConfigEvent.Done)

        assertEquals(WidgetConfig(), store.get(7))
    }

    @Test
    fun `the preview model is the one the widget builds and its images load once per change of what they show`() =
        runTest {
            players.refreshPlayer(alice.id)
            val vm = viewModel()

            val model = checkNotNull(vm.uiState.value.previewModel)

            assertEquals("Alice", (model.state as WidgetState.Profile).name)
            assertNotNull("the avatar is a placeholder at least", model.images.avatar)
            val loads = images.requests.size

            vm.onEvent(WidgetConfigEvent.ConfigChanged(WidgetConfig(backgroundOpacity = 0.5f)))

            assertEquals(0.5f, checkNotNull(vm.uiState.value.previewModel).config.backgroundOpacity)
            assertEquals("an opacity change must not reload the images", loads, images.requests.size)

            vm.onEvent(WidgetConfigEvent.ConfigChanged(WidgetConfig(showLastScore = false, showAvatar = false)))

            assertNull(checkNotNull(vm.uiState.value.previewModel).images.avatar)
        }

    @Test
    fun `an edit during a slow image load renders at once and does not cancel the load`() = runTest {
        players.refreshPlayer(alice.id)
        val gate = CompletableDeferred<Unit>()
        images.gate = gate
        val vm = viewModel()

        val first = checkNotNull(vm.uiState.value.previewModel)
        assertNull("the preview shows up without waiting for the images", first.images.avatar)
        val started = images.requests.size
        assertTrue("the load has started", started > 0)

        vm.onEvent(WidgetConfigEvent.ConfigChanged(WidgetConfig(backgroundOpacity = 0.5f)))

        assertEquals(0.5f, checkNotNull(vm.uiState.value.previewModel).config.backgroundOpacity)
        assertEquals("the edit must not restart the load", started, images.requests.size)

        gate.complete(Unit)

        val loaded = checkNotNull(vm.uiState.value.previewModel)
        assertNotNull(loaded.images.avatar)
        assertEquals("the edit made while loading is kept", 0.5f, loaded.config.backgroundOpacity)
        assertEquals("no load was cancelled", started, images.finished)
    }

    @Test
    fun `the result intent carries the widget id`() {
        assertEquals(7, configResultIntent(7).getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
    }
}

/** [FakeScoreRepository], который помнит, чьи последние скоры у него просили. */
private class RecordingLatestScores(private val fake: FakeScoreRepository = FakeScoreRepository()) :
    ScoreRepository by fake {
    val latestRequests = mutableListOf<String>()

    override suspend fun refreshLatestScore(playerId: String): DataResult<Unit> {
        latestRequests += playerId
        return DataResult.Success(Unit)
    }
}
