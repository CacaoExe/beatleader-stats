package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Дольше ожидания второго нажатия: только после него одиночное считается одиночным. */
private const val AfterDoubleTapTimeout = 1_000L
private const val LargeFont = 2f

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class GlobalMapScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<GlobalMapEvent>()
    private val restoration = StateRestorationTester(composeRule)

    private fun show(state: GlobalMapUiState, fontScale: Float = 1f) {
        restoration.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BlStatsTheme { GlobalMapScreen(state = state, onEvent = events::add) }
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

    /** Где на экране стоит точка карты [leaderboardId]. */
    private fun MapViewport.dot(layout: GlobalMapLayout, camera: MapCamera, leaderboardId: String): Offset {
        val batch = layout.territories.flatMap { it.dots }.first { leaderboardId in it.leaderboardIds }
        val i = batch.leaderboardIds.indexOf(leaderboardId)
        return Offset(screenX(camera, batch.xy[2 * i]), screenY(camera, batch.xy[2 * i + 1]))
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

        map.performTouchInput { doubleClick(focus) }
        composeRule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()

        val zoomed = viewport.zoomTo(whole, zoom = 3f, focusX = focus.x, focusY = focus.y)
        val genx = layout.territories.first { it.clan?.tag == "GENX" }
        val target = genx.dots.flatMap { it.leaderboardIds }.first { id ->
            val place = viewport.dot(layout, zoomed, id)
            place.x in 50f..viewport.width - 50f && place.y in 50f..viewport.height - 50f && id != "GENX-600"
        }
        tap(viewport.dot(layout, zoomed, target))

        assertEquals(listOf(GlobalMapEvent.OpenMap(target)), events)
    }

    @Test
    fun `moving the map does not open anything`() {
        show(SampleGlobalMap.full)

        map.performTouchInput { swipeLeft() }
        composeRule.mainClock.advanceTimeBy(AfterDoubleTapTimeout)

        assertTrue(events.isEmpty())
    }

    @Test
    fun `map describes itself for TalkBack`() {
        show(SampleGlobalMap.full)

        composeRule.onNodeWithContentDescription(
            "Map of 3,987 maps, one dot each. LUCK holds the most: 2,300 maps. The clans are listed below the map.",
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
    fun `ties are explained only when there are any`() {
        val ring = "White ring: several clans share first place."
        val tie = SampleGlobalMap.point("tie", SampleGlobalMap.luck.id, isTie = true)
        val tied = SampleGlobalMap.tiny.copy(points = SampleGlobalMap.tiny.points + tie)
        show(tied)

        composeRule.onNodeWithText(ring).assertIsDisplayed()
    }

    @Test
    fun `failed load offers a retry`() {
        show(GlobalMapUiState.Failed(DataError.Network))

        composeRule.onNodeWithText("Retry").performClick()

        assertEquals(listOf<GlobalMapEvent>(GlobalMapEvent.Retry), events)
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
