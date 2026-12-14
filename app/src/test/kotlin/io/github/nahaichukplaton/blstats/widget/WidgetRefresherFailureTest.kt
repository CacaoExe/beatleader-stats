package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

/** Отдельный класс на Robolectric: сбой пишется в `Log`, а в обычном юнит-тесте он не подменён. */
@RunWith(RobolectricTestRunner::class)
class WidgetRefresherFailureTest {
    private val clock = MutableTestClock()
    private val configs = testConfigStore(clock)
    private val checks = FakeCheckRequester()
    private var redraws = 0

    @Test
    fun `a failed check request does not stop the redraw`() = runBlocking {
        checks.failure = IOException("work database is unavailable")
        val refresher = WidgetRefresher(configs, FakeMyProfileRepository("42"), checks, clock)

        refresher.refresh(WIDGET_ID) { redraws++ }

        assertEquals(1, redraws)
    }

    @Test
    fun `a failed read of my profile does not stop the redraw`() = runBlocking {
        val profile = object : MyProfileRepository {
            override val myPlayerId: Flow<String?> = flow { throw IOException("read failed") }

            override suspend fun setMyPlayerId(playerId: String?) = Unit
        }
        val refresher = WidgetRefresher(configs, profile, checks, clock)

        refresher.refresh(WIDGET_ID) { redraws++ }

        assertEquals(1, redraws)
        assertEquals(0, checks.requests)
    }

    private companion object {
        const val WIDGET_ID = 5
    }
}
