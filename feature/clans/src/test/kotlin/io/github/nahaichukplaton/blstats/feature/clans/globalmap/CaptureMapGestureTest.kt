package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.feature.clans.DrainMainLooper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Дольше ожидания второго нажатия: только после него одиночное считается одиночным. */
private const val AfterDoubleTapTimeout = 1_000L
private const val Epsilon = 0.01f
private const val MaxFrames = 100

/** Жесты самой карты: в отличие от теста экрана, положение карты видно напрямую. */
private class MapUnderTest(private val rule: ComposeContentTestRule, map: GlobalMap) {
    val layout = layOutGlobalMap(map)
    val camera = mutableStateOf(MapCamera())
    val opened = mutableListOf<String>()

    init {
        rule.setContent {
            BlStatsTheme {
                CaptureMap(layout, camera, opened::add, Modifier.fillMaxSize().testTag(CaptureMapTag))
            }
        }
    }

    val node get() = rule.onNodeWithTag(CaptureMapTag)
    val viewport = node.fetchSemanticsNode().size.let {
        rule.density.mapViewport(it.width.toFloat(), it.height.toFloat(), layout)
    }
    val whole = viewport.clamp(MapCamera())

    /** Увеличение, с которого нажатие открывает карту: 12 dp на единицу раскладки. */
    val openZoom = with(rule.density) { 12.dp.toPx() } / viewport.scale(MapCamera())

    fun tap(at: Offset) {
        node.performTouchInput { click(at) }
        rule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)
        rule.waitForIdle()
    }

    /** Увеличение в первом кадре, где карта сдвинулась с места. */
    fun zoomInFirstFrameAfterTap(at: Offset): Float {
        rule.mainClock.autoAdvance = false
        node.performTouchInput { click(at) }
        waitForZoomOtherThan(1f)
        return camera.value.zoom
    }

    /** Часы стоят: кадры идут, пока масштаб равен [zoom]. */
    fun waitForZoomOtherThan(zoom: Float) = repeat(MaxFrames) {
        if (camera.value.zoom == zoom) rule.mainClock.advanceTimeByFrame()
    }

    fun place(id: String): Offset {
        val batch = layout.territories.flatMap { it.dots }.first { id in it.leaderboardIds }
        val i = batch.leaderboardIds.indexOf(id)
        return Offset(batch.xy[2 * i], batch.xy[2 * i + 1])
    }

    fun onScreen(id: String): Offset {
        val view = viewport.clamp(camera.value)
        return place(id).let { Offset(viewport.screenX(view, it.x), viewport.screenY(view, it.y)) }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class CaptureMapGestureTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    @Test
    fun `tap on the whole map zooms to the finger and the next one opens the dot`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)
        val middle = with(map.whole) { checkNotNull(map.layout.nearestMap(centerX, centerY, maxDistance = 5f)) }
        val finger = map.onScreen(middle)

        map.tap(finger)

        assertEquals(emptyList<String>(), map.opened)
        assertEquals(map.openZoom, map.camera.value.zoom, Epsilon)
        val moved = map.onScreen(middle)
        assertTrue("$finger -> $moved", (moved - finger).getDistance() < 1f)

        map.tap(moved)
        assertEquals(listOf(middle), map.opened)
        assertEquals(map.openZoom, map.camera.value.zoom, Epsilon)
    }

    @Test
    fun `dot at the edge of the map stays on the screen after the zoom`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)
        // Край карты прижимается к краю экрана, и точка сдвигается из-под пальца.
        val edge = map.layout.territories.flatMap { it.dots }.flatMap { it.leaderboardIds }
            .minBy { map.place(it).y }

        map.tap(map.onScreen(edge))

        val moved = map.onScreen(edge)
        assertTrue("$moved", moved.x in 0f..map.viewport.width && moved.y in 0f..map.viewport.height)
        map.tap(moved)
        assertEquals(listOf(edge), map.opened)
    }

    @Test
    fun `tap on a tag or beside the territories only zooms`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)
        val luck = map.layout.territories.first { it.clan?.tag == "LUCK" }
        val tag = Offset(map.viewport.screenX(map.whole, luck.x), map.viewport.screenY(map.whole, luck.y))

        listOf(tag, Offset(2f, 2f)).forEach { finger ->
            composeRule.runOnIdle { map.camera.value = map.whole }
            map.tap(finger)

            assertEquals(map.openZoom, map.camera.value.zoom, Epsilon)
            assertEquals(emptyList<String>(), map.opened)
        }
    }

    @Test
    fun `tap opens a map from almost twelve dp per unit and not earlier`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)
        val place = map.place("LUCK-1000")
        fun view(share: Float) = map.viewport.clamp(MapCamera(map.openZoom * share, place.x, place.y))

        composeRule.runOnIdle { map.camera.value = view(0.85f) }
        map.tap(map.onScreen("LUCK-1000"))
        assertEquals(emptyList<String>(), map.opened)
        assertEquals(map.openZoom, map.camera.value.zoom, Epsilon)

        // После поворота масштаб бывает чуть ниже порога: приближать на такую малость незачем.
        listOf(0.95f, 1f).forEach { share ->
            composeRule.runOnIdle { map.camera.value = view(share) }
            map.tap(map.onScreen("LUCK-1000"))
            assertEquals(view(share), map.camera.value)
        }
        assertEquals(listOf("LUCK-1000", "LUCK-1000"), map.opened)
    }

    @Test
    fun `tap on a moving map opens the dot that was under the finger`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)
        val place = map.place("LUCK-1000")
        composeRule.runOnIdle { map.camera.value = map.viewport.clamp(MapCamera(map.openZoom, place.x, place.y)) }
        composeRule.mainClock.autoAdvance = false
        map.node.performTouchInput { doubleClick(center) }
        map.waitForZoomOtherThan(map.openZoom)

        val view = map.viewport.clamp(map.camera.value)
        val side = with(map.viewport) {
            map.layout.nearestMap(mapX(view, width * 0.9f), mapY(view, height / 2), maxDistance = 5f)
        }
        val finger = map.onScreen(checkNotNull(side))
        map.node.performTouchInput { click(finger) }
        composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)

        assertTrue("map did not move", (map.onScreen(side) - finger).getDistance() > 50f)
        assertEquals(listOf(side), map.opened)
    }

    @Test
    fun `tap during a double tap zoom does not zoom back out`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)
        val place = map.place("LUCK-1000")
        val half = map.openZoom / 2
        composeRule.runOnIdle { map.camera.value = map.viewport.clamp(MapCamera(half, place.x, place.y)) }
        composeRule.mainClock.autoAdvance = false
        map.node.performTouchInput { doubleClick(center) }
        map.waitForZoomOtherThan(half)

        map.node.performTouchInput { click(center) }
        composeRule.mainClock.advanceTimeBy(1_500)

        assertEquals(half * 3, map.camera.value.zoom, Epsilon)
        assertEquals(emptyList<String>(), map.opened)
    }

    @Test
    fun `tap followed by a drag opens nothing`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)
        val place = map.place("LUCK-1000")
        val view = map.viewport.clamp(MapCamera(map.openZoom, place.x, place.y))
        composeRule.runOnIdle { map.camera.value = view }
        val finger = map.onScreen("LUCK-1000")

        map.node.performTouchInput {
            click(finger)
            advanceEventTime(100)
            down(finger)
            repeat(4) { moveBy(Offset(-50f, 0f)) }
            up()
        }
        composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)

        assertTrue("map did not move", map.camera.value.centerX > view.centerX)
        assertEquals(emptyList<String>(), map.opened)
    }

    @Test
    fun `finger stops the zoom that is under way`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)
        map.zoomInFirstFrameAfterTap(map.onScreen("LUCK-1000"))
        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }

        map.node.performTouchInput {
            down(center)
            moveBy(Offset(100f, 0f))
        }
        val stopped = map.camera.value.zoom
        composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)

        assertTrue("$stopped of ${map.openZoom}", stopped > 1f && stopped < map.openZoom * 0.9f)
        assertEquals(stopped, map.camera.value.zoom)
        map.node.performTouchInput { up() }
    }

    @Test
    fun `few maps are large enough to open at once`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.tiny)

        map.tap(map.onScreen("genx-map"))

        assertEquals(listOf("genx-map"), map.opened)
        assertEquals(1f, map.camera.value.zoom)
    }

    @Test
    fun `tap zooms smoothly`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)

        val first = map.zoomInFirstFrameAfterTap(map.onScreen("LUCK-1000"))

        assertTrue("$first of ${map.openZoom}", first > 1f && first < map.openZoom / 2)
    }

    @Test
    fun `double tap still zooms three times and opens nothing`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)

        map.node.performTouchInput { doubleClick(map.onScreen("LUCK-1000")) }
        composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)
        composeRule.waitForIdle()

        assertEquals(3f, map.camera.value.zoom, Epsilon)
        assertEquals(emptyList<String>(), map.opened)
    }

    @Test
    fun `two fingers zoom the map and open nothing`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)

        map.node.performTouchInput {
            pinch(
                start0 = center + Offset(-40f, 0f),
                end0 = center + Offset(-240f, 0f),
                start1 = center + Offset(40f, 0f),
                end1 = center + Offset(240f, 0f),
            )
        }
        composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)

        assertTrue("${map.camera.value}", map.camera.value.zoom > 2f)
        assertEquals(emptyList<String>(), map.opened)
    }
}

/** Системная настройка «убрать анимации». */
@OptIn(ExperimentalComposeUiApi::class)
private object NoMotion : MotionDurationScale {
    override val scaleFactor = 0f
}

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class CaptureMapWithoutMotionTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule(effectContext = NoMotion)

    @Test
    fun `tap zooms at once when animations are removed`() {
        val map = MapUnderTest(composeRule, SampleGlobalMap.full)

        val first = map.zoomInFirstFrameAfterTap(map.onScreen("LUCK-1000"))

        assertEquals(map.openZoom, first, Epsilon)
    }
}
