package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Дольше ожидания второго нажатия: только после него одиночное считается одиночным. */
private const val AfterDoubleTapTimeout = 1_000L
private const val LargeFont = 2f
private const val DotsHint = "Each dot is a ranked map."
private const val TapHint = "Tap to zoom in, then tap a dot to open its leaderboard."
private const val RingHint = "White ring: several clans share first place."

/** Место под картой между панелями приложения: в альбомной ориентации по высоте остаётся совсем немного. */
private val Portrait = DpSize(360.dp, 640.dp)
private val Landscape = DpSize(800.dp, 210.dp)
private val Narrow = DpSize(320.dp, 560.dp)

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w800dp-h800dp")
class GlobalMapScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Размер экрана; тест меняет его, чтобы повернуть экран. */
    private var screen by mutableStateOf(Portrait)
    private val events = mutableListOf<GlobalMapEvent>()
    private val restoration = StateRestorationTester(composeRule)

    private fun show(state: GlobalMapUiState, fontScale: Float = 1f) {
        restoration.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BlStatsTheme {
                    GlobalMapScreen(state = state, onEvent = events::add, modifier = Modifier.size(screen))
                }
            }
        }
    }

    private fun show(map: GlobalMap, fontScale: Float = 1f): GlobalMapLayout {
        val layout = layOutGlobalMap(map)
        show(GlobalMapUiState.Loaded(layout), fontScale)
        return layout
    }

    private val map get() = composeRule.onNodeWithTag(CaptureMapTag)

    private fun viewport(layout: GlobalMapLayout): MapViewport {
        val size = map.fetchSemanticsNode().size
        return composeRule.density.mapViewport(size.width.toFloat(), size.height.toFloat(), layout)
    }

    private fun tap(at: Offset) {
        map.performTouchInput { click(at) }
        composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)
        composeRule.waitForIdle()
    }

    /** Где в раскладке стоит точка карты [leaderboardId]. */
    private fun GlobalMapLayout.place(leaderboardId: String): Offset {
        val batch = territories.flatMap { it.dots }.first { leaderboardId in it.leaderboardIds }
        val i = batch.leaderboardIds.indexOf(leaderboardId)
        return Offset(batch.xy[2 * i], batch.xy[2 * i + 1])
    }

    /** Где эта точка на экране. */
    private fun MapViewport.dot(layout: GlobalMapLayout, camera: MapCamera, leaderboardId: String): Offset {
        val place = layout.place(leaderboardId)
        return Offset(screenX(camera, place.x), screenY(camera, place.y))
    }

    /** Дважды приближает к [focus] двойным нажатием: только на таком виде одиночное открывает карты. */
    private fun zoomIn(viewport: MapViewport, focus: Offset): MapCamera {
        repeat(2) {
            map.performTouchInput { doubleClick(focus) }
            composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)
            composeRule.waitForIdle()
        }
        val once = viewport.zoomTo(viewport.clamp(MapCamera()), zoom = 3f, focusX = focus.x, focusY = focus.y)
        return viewport.zoomTo(once, zoom = 9f, focusX = focus.x, focusY = focus.y)
    }

    @Test
    fun `tap on a dot opens that map`() {
        val layout = show(SampleGlobalMap.tiny)
        val viewport = viewport(layout)
        val camera = viewport.clamp(MapCamera())

        tap(viewport.dot(layout, camera, "genx-map"))
        tap(viewport.dot(layout, camera, "luck-map"))

        assertEquals(listOf(GlobalMapEvent.OpenMap("genx-map"), GlobalMapEvent.OpenMap("luck-map")), events)
    }

    @Test
    fun `tap far from any dot opens nothing`() {
        show(SampleGlobalMap.tiny)

        tap(Offset(2f, 2f))

        assertTrue(events.isEmpty())
    }

    @Test
    fun `double tap zooms in around the finger and the view survives recreation`() {
        val layout = show(SampleGlobalMap.full)
        val viewport = viewport(layout)
        val whole = viewport.clamp(MapCamera())
        val focus = viewport.dot(layout, whole, "GENX-600")

        val zoomed = zoomIn(viewport, focus)
        restoration.emulateSavedInstanceStateRestore()

        val genx = layout.territories.first { it.clan?.tag == "GENX" }
        val target = genx.dots.flatMap { it.leaderboardIds }.first { id ->
            val place = viewport.dot(layout, zoomed, id)
            place.x in 50f..viewport.width - 50f && place.y in 50f..viewport.height - 50f && id != "GENX-600"
        }
        tap(viewport.dot(layout, zoomed, target))

        assertEquals(listOf(GlobalMapEvent.OpenMap(target)), events)
    }

    @Test
    fun `finger moves the zoomed map and opens nothing on the way`() {
        val layout = show(SampleGlobalMap.full)
        val viewport = viewport(layout)
        val focus = viewport.dot(layout, viewport.clamp(MapCamera()), "LUCK-1000")
        zoomIn(viewport, focus)
        tap(focus)

        map.performTouchInput { swipe(start = center, end = center + Offset(-90f, -60f)) }
        composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)
        assertEquals(1, events.size)

        tap(focus)
        assertEquals(2, events.size)
        assertNotEquals(events.first(), events.last())
    }

    @Test
    fun `rotation keeps the zoomed place and the open list`() {
        val layout = show(SampleGlobalMap.full)
        composeRule.onNodeWithText("Show clans").performClick()
        val portrait = viewport(layout)
        val whole = portrait.clamp(MapCamera())
        val focus = portrait.dot(layout, whole, "LUCK-2299")
        val zoomed = zoomIn(portrait, focus)

        screen = Landscape
        composeRule.waitForIdle()

        val landscape = viewport(layout)
        assertTrue(landscape.width > landscape.height)
        tap(landscape.dot(layout, landscape.clamp(zoomed), "LUCK-2299"))
        assertEquals(listOf(GlobalMapEvent.OpenMap("LUCK-2299")), events)
        composeRule.onNodeWithText("Hide clans").assertIsDisplayed()
    }

    @Test
    fun `landscape has room for both the map and the list`() {
        screen = Landscape
        show(SampleGlobalMap.full)
        composeRule.onNodeWithText("Show clans").performClick()

        val bounds = map.assertIsDisplayed().getBoundsInRoot()
        assertEquals(Landscape.height, bounds.bottom - bounds.top)
        composeRule.onNodeWithText("LUCK").assertIsDisplayed().performClick()
        assertEquals(listOf(GlobalMapEvent.OpenClan("LUCK")), events)
    }

    @Test
    fun `map describes itself for TalkBack`() {
        show(SampleGlobalMap.full)

        composeRule.onNodeWithContentDescription(
            "Map of 3,987 maps, one dot each. LUCK holds the most: 2,300 maps. " +
                "The button next to the map lists all the clans.",
        ).assertIsDisplayed()
    }

    @Test
    fun `clan list opens under the map and leads to a clan`() {
        show(SampleGlobalMap.full)
        composeRule.onNodeWithText("LUCK").assertDoesNotExist()

        composeRule.onNodeWithText("Show clans").performClick()

        map.assertIsDisplayed()
        composeRule.onNodeWithText("2,300 maps").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("0 maps"))
        composeRule.onNodeWithText("0 maps").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("GENX"))
        composeRule.onNodeWithText("GENX").performClick()
        assertEquals(listOf(GlobalMapEvent.OpenClan("GENX")), events)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Hide clans"))
        composeRule.onNodeWithText("Hide clans").performClick()
        composeRule.onNodeWithText("GENX").assertDoesNotExist()
    }

    @Test
    fun `everything is reachable with a large font`() {
        show(SampleGlobalMap.full, fontScale = LargeFont)
        map.assertIsDisplayed()
        composeRule.onNodeWithText("Show clans").assertIsDisplayed().performClick()

        map.assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("NFL"))
        composeRule.onNodeWithText("NFL").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `hints and the button fit a narrow screen at the largest font`() {
        screen = Narrow
        show(tied(SampleGlobalMap.full), fontScale = LargeFont)

        listOf(TapHint, RingHint).forEach { hint ->
            val node = composeRule.onNodeWithText(hint).assertIsDisplayed()
            val bounds = node.getBoundsInRoot()
            assertEquals(hint, node.getUnclippedBoundsInRoot(), bounds)
            assertTrue("$bounds", bounds.left >= 16.dp && bounds.right <= Narrow.width - 16.dp)
            val layouts = mutableListOf<TextLayoutResult>()
            node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            assertFalse("$hint is cut", layouts.single().hasVisualOverflow)
        }
        val button = composeRule.onNodeWithText("Show clans")
        assertEquals(button.getUnclippedBoundsInRoot(), button.getBoundsInRoot())
        val mapHeight = map.getBoundsInRoot().let { it.bottom - it.top }
        assertTrue("map is only $mapHeight high", mapHeight >= Narrow.height / 2)
        // Все три подсказки сюда не помещаются: кнопка ушла бы за край.
        composeRule.onNodeWithText(DotsHint).assertDoesNotExist()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the first hint tells what a dot is`() {
        show(SampleGlobalMap.full)

        val dots = composeRule.onNodeWithText(DotsHint).assertIsDisplayed().getBoundsInRoot()
        val tap = composeRule.onNodeWithText(TapHint).assertIsDisplayed().getBoundsInRoot()
        assertTrue("$dots, $tap", dots.bottom <= tap.top)
        val mapHeight = map.getBoundsInRoot().let { it.bottom - it.top }
        assertTrue("map is only $mapHeight high", mapHeight >= Portrait.height * 3 / 4)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the dots are explained on a narrow screen at the largest font`() {
        screen = Narrow
        show(SampleGlobalMap.full, fontScale = LargeFont)

        assertFullyVisible(DotsHint, TapHint, "Show clans")
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `all the hints fit a usual screen at the largest font`() {
        show(tied(SampleGlobalMap.full), fontScale = LargeFont)

        assertFullyVisible(DotsHint, TapHint, RingHint, "Show clans")
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `hints and the button fit next to the map in landscape`() {
        screen = Landscape
        show(tied(SampleGlobalMap.full))

        assertFullyVisible(DotsHint, TapHint, RingHint, "Show clans")
        assertEquals(Landscape.height, map.getBoundsInRoot().let { it.bottom - it.top })
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the dots hint makes room for the button in a low landscape at the largest font`() {
        screen = DpSize(640.dp, 210.dp)
        show(SampleGlobalMap.full, fontScale = LargeFont)

        assertFullyVisible(TapHint, "Show clans")
        composeRule.onNodeWithText(DotsHint).assertDoesNotExist()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the dots hint makes room for the button in a landscape with ties at the largest font`() {
        screen = DpSize(800.dp, 240.dp)
        show(tied(SampleGlobalMap.full), fontScale = LargeFont)

        assertFullyVisible(TapHint, RingHint, "Show clans")
        composeRule.onNodeWithText(DotsHint).assertDoesNotExist()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the dots are explained in a usual landscape at the largest font`() {
        screen = DpSize(640.dp, 280.dp)
        show(SampleGlobalMap.full, fontScale = LargeFont)

        assertFullyVisible(DotsHint, TapHint, "Show clans")
    }

    private fun assertFullyVisible(vararg texts: String) = texts.forEach { text ->
        val node = composeRule.onNodeWithText(text).assertIsDisplayed()
        assertEquals(text, node.getUnclippedBoundsInRoot(), node.getBoundsInRoot())
    }

    @Test
    fun `ties are explained when there are any`() {
        show(tied(SampleGlobalMap.tiny))

        composeRule.onNodeWithText(RingHint).assertIsDisplayed()
    }

    @Test
    fun `ties are not mentioned when there are none`() {
        show(SampleGlobalMap.tiny)

        composeRule.onNodeWithText(TapHint).assertIsDisplayed()
        composeRule.onNodeWithText(RingHint).assertDoesNotExist()
    }

    @Test
    fun `clan list has room in landscape with a large font and ties`() {
        screen = Landscape
        show(tied(SampleGlobalMap.full), fontScale = LargeFont)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Show clans"))
        composeRule.onNodeWithText("Show clans").performClick()

        // Первая строка видна сразу после открытия, без прокрутки.
        composeRule.onNodeWithText("LUCK").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("NFL"))
        composeRule.onNodeWithText("NFL").assertIsDisplayed().performClick()
        assertEquals(listOf(GlobalMapEvent.OpenClan("NFL")), events)
        assertEquals(Landscape.height, map.getBoundsInRoot().let { it.bottom - it.top })
    }

    private fun tied(map: GlobalMap): GlobalMap =
        map.copy(points = map.points + SampleGlobalMap.point("tie", SampleGlobalMap.luck.id, isTie = true))

    @Test
    fun `failed load offers a retry`() {
        show(GlobalMapUiState.Failed(DataError.Network))

        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<GlobalMapEvent>(GlobalMapEvent.Retry), events)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `retry of a failed load is reachable in landscape at font scale 2`() {
        screen = Landscape
        show(GlobalMapUiState.Failed(DataError.Network), fontScale = LargeFont)

        composeRule.onNodeWithText("Retry").performScrollTo()
        val retry = composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot()
        assertTrue("Retry ends at ${retry.bottom}", retry.bottom <= Landscape.height)
        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<GlobalMapEvent>(GlobalMapEvent.Retry), events)
    }

    @Test
    fun `failed load stays at the top in portrait`() {
        show(GlobalMapUiState.Failed(DataError.Network))

        assertTrue(composeRule.onNodeWithText("Retry").getUnclippedBoundsInRoot().bottom < Portrait.height / 2)
    }

    @Test
    fun `map without points has its own state`() {
        show(GlobalMapUiState.Empty)

        composeRule.onNodeWithText("No captured maps").assertIsDisplayed()
    }

    @Test
    fun `loading is announced`() {
        show(GlobalMapUiState.Loading)

        composeRule.onNodeWithContentDescription("Loading the global map").assertIsDisplayed()
    }
}
