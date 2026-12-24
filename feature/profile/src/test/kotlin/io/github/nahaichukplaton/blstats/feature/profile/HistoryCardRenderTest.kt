package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.util.Locale

/**
 * Рисует настоящий график и ждёт, пока слой линии реально отрисуется: Vico проверяет тип слоя при отрисовке,
 * поэтому падение «Unexpected CartesianLayer implementation» оставляет список отрисовок пустым.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HistoryCardRenderTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    // Именно v2: в v1 эффекты идут на UnconfinedTestDispatcher и выполняются сразу. Vico регистрирует получателя
    // в scope.launch, а сразу следом сам же отписывает его; на устройстве launch уходит в очередь и отписка
    // стоит раньше регистрации, в v1 они гоняются, и под нагрузкой график остаётся без модели.
    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val history = (0L..4L).map {
        RankHistoryPoint(
            timestamp = Instant.ofEpochSecond(1_790_000_000 + it * 86_400),
            pp = 1000.0 + it * 100,
            rank = 5000 - it.toInt() * 100,
            countryRank = 10,
            averageRankedAccuracy = 0.9,
        )
    }

    @Test
    fun `visible chart draws the line and clips it while it is revealed`() {
        val probe = RevealDrawProbe()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                HistoryCard(
                    history = history,
                    mode = ChartMode.Rank,
                    expanded = true,
                    locale = Locale.US,
                    onEvent = {},
                    drawProbe = probe,
                )
            }
        }
        composeRule.onNodeWithTag(HISTORY_CHART_TAG).assertIsDisplayed()
        advanceUntil("the line layer must draw") { probe.draws.isNotEmpty() }

        // Видимость доходит до анимации с задержкой: ждём, пока линия начнёт открываться.
        advanceUntil("the reveal must start") { probe.draws.lastOrNull()?.clip?.let { it.right > it.left } == true }
        composeRule.mainClock.advanceTimeBy(HISTORY_REVEAL_MILLIS / 2L)
        drawFrame()
        val midway = probe.draws.last()
        val clip = requireNotNull(midway.clip)
        assertTrue("clip right ${clip.right} must stay inside ${midway.bounds.right}", clip.right < midway.bounds.right)
        assertTrue("clip must have opened, was $clip", clip.right > midway.bounds.left)
        assertTrue("clip must cover the layer vertically", clip.top <= midway.bounds.top)
        assertTrue("clip must cover the layer vertically", clip.bottom >= midway.bounds.bottom)

        composeRule.mainClock.advanceTimeBy(HISTORY_REVEAL_MILLIS.toLong())
        drawFrame()
        assertNull(probe.draws.last().clip)
    }

    @Test
    fun `chart below the fold stays hidden until scrolled into view`() {
        val probe = RevealDrawProbe()
        val scroll = ScrollState(0)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                Box(Modifier.size(width = 360.dp, height = 300.dp)) {
                    Column(Modifier.verticalScroll(scroll)) {
                        Spacer(Modifier.height(1_000.dp))
                        HistoryCard(
                            history = history,
                            mode = ChartMode.Rank,
                            expanded = true,
                            locale = Locale.US,
                            onEvent = {},
                            drawProbe = probe,
                        )
                    }
                }
            }
        }
        // Вне экрана график обрезан и слой может не рисоваться вовсе; если рисуется, то под пустым клипом.
        repeat(BELOW_FOLD_FRAMES) {
            Thread.sleep(FRAME_REAL_DELAY_MS)
            composeRule.mainClock.advanceTimeBy(HISTORY_REVEAL_MILLIS.toLong() / BELOW_FOLD_FRAMES)
            drawFrame()
        }
        probe.draws.forEach {
            val clip = requireNotNull(it.clip) { "line must not be revealed below the fold" }
            assertEquals(clip.left, clip.right, 0f)
        }

        val drawsBefore = probe.draws.size
        composeRule.runOnUiThread { scroll.dispatchRawDelta(SCROLL_TO_CHART_PX) }
        advanceUntil("the line must be drawn once scrolled into view") { probe.draws.size > drawsBefore }
        // Если бы линия уже проиграла анимацию за кадром, первый же кадр был бы без клипа.
        assertTrue("the reveal must start only now", probe.draws[drawsBefore].clip != null)
        advanceUntil("the line must start once scrolled into view") {
            probe.draws.lastOrNull()?.clip?.let { it.right > it.left } == true
        }
        composeRule.mainClock.advanceTimeBy(HISTORY_REVEAL_MILLIS.toLong())
        advanceUntil("the line must finish") { probe.draws.lastOrNull()?.clip == null }
    }

    @Test
    fun `line is drawn on every time the card is expanded`() {
        val probe = RevealDrawProbe()
        var expanded by mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BlStatsTheme {
                HistoryCard(
                    history = history,
                    mode = ChartMode.Rank,
                    expanded = expanded,
                    locale = Locale.US,
                    onEvent = {},
                    drawProbe = probe,
                )
            }
        }
        fun setExpanded(value: Boolean) {
            composeRule.runOnUiThread {
                expanded = value
                Snapshot.sendApplyNotifications()
            }
            repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
        }

        repeat(2) { round ->
            probe.draws.clear()
            setExpanded(true)
            advanceUntil("the line must draw, round $round") { probe.draws.isNotEmpty() }
            assertTrue("the line must start hidden, round $round", probe.draws.first().clip != null)
            advanceUntil("the reveal must start, round $round") {
                probe.draws.lastOrNull()?.clip?.let { it.right > it.left } == true
            }
            composeRule.mainClock.advanceTimeBy(HISTORY_REVEAL_MILLIS.toLong())
            advanceUntil("the line must finish, round $round") { probe.draws.last().clip == null }
            setExpanded(false)
            composeRule.onNodeWithTag(HISTORY_CHART_TAG).assertDoesNotExist()
        }
    }

    /** Robolectric сам не рисует кадры: снимок узла заставляет отрисовать график с текущим прогрессом. */
    private fun drawFrame() {
        composeRule.waitForIdle()
        composeRule.onRoot().captureToImage()
    }

    private fun advanceUntil(message: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + MAX_WAIT_NANOS
        while (!condition() && System.nanoTime() < deadline) {
            // Модель Vico доставляется в реальном времени, а часы теста стоят: даём ей дойти между кадрами.
            Thread.sleep(FRAME_REAL_DELAY_MS)
            composeRule.mainClock.advanceTimeByFrame()
            drawFrame()
        }
        assertTrue(message, condition())
    }

    private companion object {
        // Первый тест в JVM ждёт прогрева Robolectric и Vico: локально ~15 с, на загруженном CI дольше.
        // Ждём по реальному времени, а не по числу кадров.
        val MAX_WAIT_NANOS = java.util.concurrent.TimeUnit.MINUTES.toNanos(2)
        const val BELOW_FOLD_FRAMES = 6
        const val FRAME_REAL_DELAY_MS = 25L
        const val SCROLL_TO_CHART_PX = 5_000f
    }
}
