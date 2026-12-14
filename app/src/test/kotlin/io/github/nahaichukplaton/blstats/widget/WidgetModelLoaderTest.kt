package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.core.data.repository.Appearance
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeRepository
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeThemeRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Instant

private class FakeImageSource(var available: Boolean = true) : WidgetImageSource {
    val requests = mutableListOf<Pair<String?, Int>>()

    /** Следующая загрузка падает с ошибкой (одна). */
    var failNext = false

    override suspend fun load(url: String?, sizePx: Int): Bitmap? {
        requests += url to sizePx
        if (failNext) {
            failNext = false
            error("image source failure")
        }
        return if (available && url != null) {
            Bitmap.createBitmap(sizePx * 2, sizePx * 3, Bitmap.Config.ARGB_8888)
        } else {
            null
        }
    }
}

/** Каждая загрузка занимает [LOAD_MILLIS] виртуального времени, как таймаут Coil. */
private class SlowImageSource : WidgetImageSource {
    override suspend fun load(url: String?, sizePx: Int): Bitmap? {
        delay(LOAD_MILLIS)
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    }
}

private const val LOAD_MILLIS = 8_000L
private const val RETRY_WAIT_MILLIS = 5_000L

/** Тема, чей поток падает с ошибкой чтения на первых [failures] значениях, как DataStore при сбое диска. */
private class FlakyTheme(
    private val delegate: FakeThemeRepository,
    var failures: Int = 0,
) : ThemeRepository by delegate {
    override val appearance: Flow<Appearance> = delegate.appearance.onEach {
        if (failures > 0) {
            failures--
            throw IOException("read failed")
        }
    }
}

/** `observe(id).first()`: модель сейчас. */
private suspend fun WidgetModelLoader.load(id: Int): WidgetModel = observe(id).first()

@RunWith(RobolectricTestRunner::class)
class WidgetModelLoaderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alice = SampleData.alice.copy(avatarUrl = "https://example.test/alice.png")
    private val store = testConfigStore()
    private val myProfile = FakeMyProfileRepository(alice.id)
    private val players = FakePlayerRepository(listOf(alice, SampleData.bob))
    private val images = FakeImageSource()
    private val checks = FakeCheckRequester()
    private val theme = FakeThemeRepository()
    private val flakyTheme = FlakyTheme(theme)
    private var scores = FakeScoreRepository()

    private fun loader(source: WidgetImageSource = images) = WidgetModelLoader(
        context = context,
        configs = store,
        myProfile = myProfile,
        players = players,
        scores = scores,
        theme = flakyTheme,
        images = source,
        checks = checks,
        clock = MutableTestClock(),
    )

    private suspend fun cacheAlice() {
        players.refreshPlayer(alice.id)
        store.save(5, WidgetConfig())
    }

    @Test
    fun `without a pinned profile the widget asks to pick one and opens the app`() = runBlocking {
        myProfile.setMyPlayerId(null)

        val model = loader().load(5)

        assertEquals(WidgetState.NoProfile, model.state)
        assertEquals(TapTarget.App, model.tap)
        assertEquals(emptyList<Pair<String?, Int>>(), images.requests)
    }

    @Test
    fun `a profile that is not cached yet is loading and loads no pictures`() = runBlocking {
        val model = loader().load(5)

        assertEquals(WidgetState.Loading, model.state)
        assertNull(model.images.avatar)
        assertNull(model.images.cover)
    }

    @Test
    fun `a cached profile gets a downscaled round avatar`() = runBlocking {
        cacheAlice()

        val model = loader().load(5)

        assertEquals("Alice", (model.state as WidgetState.Profile).name)
        assertEquals(listOf<Pair<String?, Int>>("https://example.test/alice.png" to AVATAR_PX), images.requests)
        assertEquals(AVATAR_PX, model.images.avatar?.width)
        assertEquals(AVATAR_PX, model.images.avatar?.height)
    }

    @Test
    fun `a failed avatar download shows a placeholder`() = runBlocking {
        cacheAlice()
        images.available = false

        val model = loader().load(5)

        assertEquals(AVATAR_PX, model.images.avatar?.width)
        assertTrue(model.state is WidgetState.Profile)
    }

    @Test
    fun `the avatar is not requested when it is switched off`() = runBlocking {
        players.refreshPlayer(alice.id)
        store.save(5, WidgetConfig(showAvatar = false))

        val model = loader().load(5)

        assertNull(model.images.avatar)
        assertEquals(emptyList<Pair<String?, Int>>(), images.requests)
    }

    @Test
    fun `the last score gets a cover and the skill triangle is drawn`() = runBlocking {
        players.refreshPlayer(alice.id)
        store.save(5, WidgetConfig(showLastScore = true, showSkillTriangle = true, showAvatar = false))

        val model = loader().load(5)

        val profile = model.state as WidgetState.Profile
        assertNotNull(profile.lastScore)
        assertEquals(COVER_PX, model.images.cover?.width)
        assertEquals(TRIANGLE_PX, model.images.triangle?.width)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `the avatar and the cover load in parallel, not one after another`() = runTest {
        players.refreshPlayer(alice.id)
        store.save(5, WidgetConfig(showLastScore = true, showAvatar = true))

        val model = loader(SlowImageSource()).load(5)

        assertNotNull(model.images.avatar)
        assertNotNull(model.images.cover)
        assertEquals(LOAD_MILLIS, testScheduler.currentTime)
    }

    @Test
    fun `a missing last score does not break the widget`() = runBlocking {
        players.refreshPlayer(alice.id)
        scores = FakeScoreRepository(scores = emptyList())
        store.save(5, WidgetConfig(showLastScore = true, tapAction = WidgetTapAction.OpenLastScore))

        val model = loader().load(5)

        assertNull((model.state as WidgetState.Profile).lastScore)
        assertNull(model.images.cover)
        // Without a score the tap falls back to the profile.
        assertEquals(TapTarget.Profile(alice.id), model.tap)
    }

    @Test
    fun `a chosen player is shown instead of my profile`() = runBlocking {
        players.refreshPlayer(SampleData.bob.id)
        store.save(5, WidgetConfig(playerId = SampleData.bob.id, tapAction = WidgetTapAction.OpenProfile))

        val model = loader().load(5)

        assertEquals("Bob", (model.state as WidgetState.Profile).name)
        assertEquals(TapTarget.Profile(SampleData.bob.id), model.tap)
    }

    @Test
    fun `the first render of a new widget adopts the pending config once and asks for a check`() = runBlocking {
        val pending = WidgetConfig(playerId = SampleData.bob.id, showAvatar = false)
        store.savePending(pending)

        val first = loader().load(9)
        val second = loader().load(9)

        assertEquals(pending, first.config)
        assertEquals(pending, second.config)
        assertEquals(1, checks.requests)
        // The pending config is gone: another new widget starts from the defaults.
        assertEquals(WidgetConfig(), loader().load(10).config)
    }

    /** Подписывается на `observe(5)`; все выданные модели копятся в списке. */
    private fun TestScope.observeModels(loader: WidgetModelLoader = loader()): List<WidgetModel> {
        val models = mutableListOf<WidgetModel>()
        backgroundScope.launch { loader.observe(5).toList(models) }
        runCurrent()
        return models
    }

    @Test
    fun `observe gives a new model with the new background when the widget settings change`() = runTest {
        store.save(5, WidgetConfig(background = WidgetBackground.Dark))
        val models = observeModels()
        assertTrue(models.single().day.backdrop is WidgetBackdrop.Solid)

        store.save(5, WidgetConfig(background = WidgetBackground.AppTheme))
        runCurrent()

        assertEquals(2, models.size)
        assertEquals(WidgetBackground.AppTheme, models.last().config.background)
        assertTrue(models.last().day.backdrop is WidgetBackdrop.Gradient)
    }

    @Test
    fun `observe gives a new model with the colors of the new palette when the theme changes`() = runTest {
        store.save(5, WidgetConfig(background = WidgetBackground.AppTheme))
        val models = observeModels()
        val before = models.single().day.backdrop

        theme.setTheme(ThemeChoice.Dusk)
        runCurrent()

        assertEquals(2, models.size)
        assertNotEquals(before, models.last().day.backdrop)
    }

    @Test
    fun `observe follows the button shape`() = runTest {
        store.save(5, WidgetConfig())
        val models = observeModels()

        theme.setButtonShape(ButtonShapeChoice.Pill)
        runCurrent()

        assertEquals(2, models.size)
        assertEquals(widgetCornerDp(ButtonShapeChoice.Pill), models.last().cornerDp)
    }

    @Test
    fun `observe gives a profile as soon as it is cached`() = runTest {
        store.save(5, WidgetConfig())
        val models = observeModels()
        assertEquals(WidgetState.Loading, models.single().state)

        players.refreshPlayer(alice.id)
        runCurrent()

        assertEquals("Alice", (models.last().state as WidgetState.Profile).name)
    }

    @Test
    fun `observe follows my profile when it changes`() = runTest {
        players.refreshPlayer(alice.id)
        players.refreshPlayer(SampleData.bob.id)
        store.save(5, WidgetConfig())
        val models = observeModels()

        myProfile.setMyPlayerId(SampleData.bob.id)
        runCurrent()

        assertEquals("Bob", (models.last().state as WidgetState.Profile).name)
    }

    @Test
    fun `observe updates the refresh time when the player is refreshed`() = runTest {
        players.refreshPlayer(alice.id)
        store.save(5, WidgetConfig())
        val models = observeModels()
        assertNull((models.single().state as WidgetState.Profile).updatedAt)
        val at = Instant.parse("2026-12-01T09:59:00Z")

        store.markRefreshed(alice.id, at)
        runCurrent()

        assertEquals(at, (models.last().state as WidgetState.Profile).updatedAt)
    }

    @Test
    fun `observe does not repeat a model when nothing the widget shows has changed`() = runTest {
        players.refreshPlayer(alice.id)
        store.save(5, WidgetConfig())
        val models = observeModels()

        theme.setTheme(ThemeChoice.Saber)
        store.save(5, WidgetConfig())
        store.save(6, WidgetConfig(background = WidgetBackground.Dark))
        store.markRefreshed(SampleData.bob.id, Instant.parse("2026-12-01T09:00:00Z"))
        runCurrent()

        assertEquals(1, models.size)
    }

    @Test
    fun `observe adopts the pending config once and asks for one check`() = runTest {
        store.savePending(WidgetConfig(playerId = SampleData.bob.id, showAvatar = false))

        val models = observeModels()
        runCurrent()

        assertEquals(SampleData.bob.id, models.first().config.playerId)
        assertEquals(1, checks.requests)
    }

    @Test
    fun `the first model is built once`() = runTest {
        players.refreshPlayer(alice.id)
        store.save(5, WidgetConfig(showAvatar = true))
        val loader = loader()

        val models = loader.models(backgroundScope, 5)
        runCurrent()

        assertEquals(1, images.requests.size)
        assertEquals("Alice", (models.value.state as WidgetState.Profile).name)
    }

    @Test
    fun `a shared model flow stops following when its scope ends`() = runTest {
        players.refreshPlayer(alice.id)
        store.save(5, WidgetConfig(showAvatar = true, background = WidgetBackground.AppTheme))
        val scope = CoroutineScope(coroutineContext + Job())
        val models = loader().models(scope, 5)
        val before = models.value

        theme.setTheme(ThemeChoice.Dusk)
        runCurrent()
        val followed = models.value
        scope.cancel()
        theme.setTheme(ThemeChoice.Saber)
        runCurrent()

        assertNotEquals(before.day.backdrop, followed.day.backdrop)
        assertSame(followed, models.value)
    }

    @Test
    fun `a failure while building a model is skipped and the next change recovers`() = runTest {
        players.refreshPlayer(alice.id)
        store.save(5, WidgetConfig(showAvatar = true))
        images.failNext = true
        val models = observeModels()
        assertEquals(0, models.size)

        store.save(5, WidgetConfig(showAvatar = true, showName = false))
        runCurrent()

        assertEquals(1, models.size)
        assertEquals(false, models.single().config.showName)
    }

    @Test
    fun `a one-off read failure before the first model is retried and the model still arrives`() = runTest {
        store.save(5, WidgetConfig())
        flakyTheme.failures = 1

        val models = loader().models(backgroundScope, 5)

        assertTrue(models.value.state is WidgetState.Loading)
    }

    @Test
    fun `a read failure after the first model is retried and following continues`() = runTest {
        store.save(5, WidgetConfig(background = WidgetBackground.AppTheme))
        val models = loader().models(backgroundScope, 5)
        val before = models.value

        flakyTheme.failures = 1
        theme.setTheme(ThemeChoice.Dusk)
        runCurrent()
        // The failed read waits before it tries again.
        assertSame(before, models.value)
        advanceTimeBy(RETRY_WAIT_MILLIS)
        runCurrent()

        assertNotEquals(before.day.backdrop, models.value.day.backdrop)
    }

    @Test
    fun `a permanent read failure is thrown instead of hanging`() = runTest {
        store.save(5, WidgetConfig())
        flakyTheme.failures = Int.MAX_VALUE

        // Like the Glance session: the failure ends the scope and comes out of `models`.
        val scope = CoroutineScope(coroutineContext + Job() + CoroutineExceptionHandler { _, _ -> })

        val failure = runCatching { loader().models(scope, 5) }.exceptionOrNull()

        assertTrue(failure is IOException)
    }
}
