package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Duration

class WidgetRefresherTest {
    private val clock = MutableTestClock()
    private val configs = testConfigStore(clock)
    private val checks = FakeCheckRequester()
    private var redraws = 0
    private lateinit var refresher: WidgetRefresher

    @BeforeEach
    fun setUp() {
        refresher = WidgetRefresher(configs, FakeMyProfileRepository("42"), checks, clock)
    }

    private suspend fun tap(widgetId: Int = WIDGET_ID) = refresher.refresh(widgetId) { redraws++ }

    private suspend fun refreshedAgo(seconds: Long, playerId: String = "42") =
        configs.markRefreshed(playerId, clock.instant().minusSeconds(seconds))

    @Test
    fun `a player refreshed 30 seconds ago is not checked again but the widget is redrawn`() = runBlocking {
        refreshedAgo(30)

        tap()

        assertEquals(0, checks.requests)
        assertEquals(1, redraws)
    }

    @Test
    fun `a player refreshed 61 seconds ago is checked and the widget is redrawn`() = runBlocking {
        refreshedAgo(61)

        tap()

        assertEquals(1, checks.requests)
        assertEquals(1, redraws)
    }

    @Test
    fun `the throttle ends exactly at the threshold`() = runBlocking {
        refreshedAgo(WidgetRefresher.MIN_REFRESH_INTERVAL.seconds)

        tap()

        assertEquals(1, checks.requests)
    }

    @Test
    fun `a player who was never refreshed is checked`() = runBlocking {
        tap()

        assertEquals(1, checks.requests)
        assertEquals(1, redraws)
    }

    @Test
    fun `a refresh time in the future does not block checks`() = runBlocking {
        configs.markRefreshed("42", clock.instant().plus(Duration.ofHours(1)))

        tap()

        assertEquals(1, checks.requests)
    }

    @Test
    fun `a widget without a config throttles by my profile`() = runBlocking {
        refreshedAgo(10, playerId = "42")

        tap()

        assertEquals(0, checks.requests)
    }

    @Test
    fun `a widget with its own player throttles by that player`() = runBlocking {
        configs.save(WIDGET_ID, WidgetConfig(playerId = "7"))
        refreshedAgo(10, playerId = "42")

        tap()
        assertEquals(1, checks.requests)

        refreshedAgo(10, playerId = "7")
        tap()
        assertEquals(1, checks.requests)
        assertEquals(2, redraws)
    }

    @Test
    fun `without any player the check is requested`() = runBlocking {
        val refresher = WidgetRefresher(configs, FakeMyProfileRepository(null), checks, clock)

        refresher.refresh(WIDGET_ID) { redraws++ }

        assertEquals(1, checks.requests)
        assertEquals(1, redraws)
    }

    private companion object {
        const val WIDGET_ID = 5
    }
}
