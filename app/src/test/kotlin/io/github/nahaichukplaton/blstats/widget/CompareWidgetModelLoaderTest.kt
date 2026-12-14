package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeScoreRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeThemeRepository
import io.github.nahaichukplaton.blstats.feature.compare.domain.ComparePlayersUseCase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

private class CompareImageSource : WidgetImageSource {
    val requests = mutableListOf<String?>()

    override suspend fun load(url: String?, sizePx: Int): Bitmap? {
        requests += url
        return if (url != null) Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888) else null
    }
}

@RunWith(RobolectricTestRunner::class)
class CompareWidgetModelLoaderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alice = SampleData.alice.copy(avatarUrl = "https://example.test/alice.png")
    private val bob = SampleData.bob.copy(avatarUrl = "https://example.test/bob.png")
    private val profileConfigs = testConfigStore()
    private val store = testCompareConfigStore()
    private val myProfile = FakeMyProfileRepository(alice.id)
    private val players = FakePlayerRepository(listOf(alice, bob, SampleData.alice.copy(id = "3", name = "Carol")))
    private val scores = FakeScoreRepository()
    private val pins = FakePinnedComparisonRepository(PinnedComparison(alice.id, bob.id))
    private val images = CompareImageSource()
    private val checks = FakeCheckRequester()
    private val signal = CompareCacheSignal()

    private val data = CompareWidgetData(
        pinned = pins,
        myProfile = myProfile,
        players = players,
        scores = scores,
        comparison = ComparePlayersUseCase(players, scores),
        configs = profileConfigs,
        signal = signal,
    )

    private fun loader() = CompareWidgetModelLoader(
        context = context,
        configs = store,
        data = data,
        theme = FakeThemeRepository(),
        images = images,
        checks = checks,
        clock = MutableTestClock(),
    )

    private suspend fun cachePair() {
        players.refreshPlayer(alice.id)
        players.refreshPlayer(bob.id)
        store.save(5, CompareWidgetConfig())
    }

    /** Заполняет кэш, из которого `cached` собирает счёт: топы обоих и скор Боба на карте, которой нет в его топе. */
    private suspend fun cacheComparison() {
        scores.getTopScores(alice.id, 50)
        scores.getTopScores(bob.id, 50)
        val onlyAlice = SampleData.scores.first { it.id == 1L }
        scores.getScoreOnMap(bob.id, onlyAlice.key)
    }

    private suspend fun model(): CompareWidgetModel = loader().observe(5).first()

    @Test
    fun `nothing pinned shows the prompt and opens the app`() = runBlocking {
        pins.unpin()

        val model = model()

        assertEquals(CompareWidgetState.NoPin, model.state)
        assertEquals(TapTarget.App, model.tap)
        assertTrue(images.requests.isEmpty())
    }

    @Test
    fun `a pair whose profiles are not cached is loading`() = runBlocking {
        assertEquals(CompareWidgetState.Loading, model().state)
    }

    @Test
    fun `a cached pair shows both players and the difference`() = runBlocking {
        cachePair()

        val state = model().state as CompareWidgetState.Ready

        assertEquals("Alice", state.a.name)
        assertEquals("Bob", state.b.name)
        assertEquals("+520.50", state.ppDifference.text)
        assertEquals(bob.id, state.opponentId)
        assertNull(state.wins)
        // Мой скор на этой карте в кэше не спрашивали: «не играл» не выдумывается.
        assertEquals(CompareMyScore.Unknown, state.lastScore?.mine)
    }

    @Test
    fun `wins come from the cache and only from it`() = runBlocking {
        cachePair()
        cacheComparison()

        val state = model().state as CompareWidgetState.Ready

        assertEquals("1 : 1", state.wins)
        // Фоновая сборка модели не ходит за топами: в «сеть» за топом никто не обращался сверх кэширования выше.
        assertEquals(listOf(alice.id, bob.id), scores.topRequests)
    }

    private fun winsOf(model: CompareWidgetModel) = (model.state as CompareWidgetState.Ready).wins

    @Test
    fun `a comparison finished in the app refreshes the wins of a live widget`() = runBlocking {
        cachePair()
        val models = mutableListOf<CompareWidgetModel>()
        val job = launch { loader().observe(5).collect { models += it } }
        withTimeout(10_000) { while (models.isEmpty()) delay(10) }
        assertNull((models.last().state as CompareWidgetState.Ready).wins)

        cacheComparison()
        signal.onComparisonCached(alice.id, bob.id)

        withTimeout(10_000) { while (winsOf(models.last()) == null) delay(10) }
        assertEquals("1 : 1", (models.last().state as CompareWidgetState.Ready).wins)
        job.cancel()
    }

    @Test
    fun `the last score of the opponent is compared with mine from the cache`() = runBlocking {
        cachePair()
        val bobsLatest = SampleData.scores.first { it.id == 4L }
        scores.getScoreOnMap(alice.id, bobsLatest.key)

        val last = checkNotNull((model().state as CompareWidgetState.Ready).lastScore)

        assertEquals(4L, last.scoreId)
        assertTrue(last.mine is CompareMyScore.Played)
        assertNotNull(images.requests)
    }

    @Test
    fun `the tap follows the config and falls back`() = runBlocking {
        cachePair()
        store.save(5, CompareWidgetConfig(tapAction = CompareTapAction.OpenComparison))

        assertEquals(TapTarget.Compare(alice.id, bob.id), model().tap)

        store.save(5, CompareWidgetConfig(tapAction = CompareTapAction.OpenOpponentScore))
        scores.getScoreOnMap(alice.id, SampleData.scores.first { it.id == 4L }.key)

        assertEquals(TapTarget.Score(4), model().tap)
    }

    @Test
    fun `avatars and the cover are loaded by the config`() = runBlocking {
        cachePair()

        model()
        assertTrue(images.requests.containsAll(listOf(alice.avatarUrl, bob.avatarUrl)))

        images.requests.clear()
        store.save(5, CompareWidgetConfig(showAvatars = false, showLastScore = false))
        model()

        assertTrue(images.requests.isEmpty())
    }

    @Test
    fun `the model follows a new pin without being asked`() = runBlocking {
        cachePair()
        players.refreshPlayer("3")
        launch {
            delay(100)
            pins.pin(alice.id, "3")
        }

        val state = withTimeout(10_000) {
            loader().observe(5).first { (it.state as? CompareWidgetState.Ready)?.b?.id == "3" }.state
        }

        assertEquals("Carol", (state as CompareWidgetState.Ready).b.name)
    }

    @Test
    fun `a pending config adopted on the first draw asks for a check`() = runBlocking {
        cachePair()
        store.delete(5)
        store.savePending(CompareWidgetConfig(showWins = false))

        val model = model()

        assertEquals(false, model.config.showWins)
        assertEquals(1, checks.requests)
    }

    @Test
    fun `no check is requested without a pending config`() = runBlocking {
        cachePair()

        model()

        assertEquals(0, checks.requests)
    }

    @Test
    fun `the refresh time of the pair is shown as updated`() = runBlocking {
        cachePair()
        val at = Instant.parse("2026-12-01T09:00:00Z")
        profileConfigs.markRefreshed(compareRefreshKey(PinnedComparison(alice.id, bob.id)), at)

        assertEquals(at, (model().state as CompareWidgetState.Ready).updatedAt)
    }
}
