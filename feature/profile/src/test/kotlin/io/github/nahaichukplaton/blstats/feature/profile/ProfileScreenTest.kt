package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class ProfileScreenTest {
    // Height of a full-size hero value in px, measured with the theme and density of the screen under test.
    private var fullValueHeightPx = 0f

    @get:Rule
    val composeRule = createComposeRule()

    private val section = ProfileSection(
        refresh = {},
        items = { item(key = "probe") { Text("scores-probe") } },
    )

    private fun show(state: ProfileUiState, onEvent: (ProfileEvent) -> Unit = {}) {
        composeRule.setContent {
            BlStatsTheme { ProfileScreen(state = state, onEvent = onEvent, scores = section) }
        }
    }

    private fun stateWithPin(pinned: Boolean) =
        ProfileUiState(playerId = SampleData.alice.id, player = SampleData.alice, isMyProfile = pinned)

    private fun showHero(pp: Double, rank: Int) {
        val player = SampleData.alice.copy(pp = pp, rank = rank)
        show(ProfileUiState(playerId = player.id, player = player))
    }

    private fun boundsOf(text: String) =
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun assertWholeOnOneLine(text: String) {
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.first()
        assertEquals("'$text' must take one line", 1, layout.lineCount)
        assertFalse("'$text' must not be ellipsized", layout.isLineEllipsized(0))
        // hasVisualOverflow здесь не годится: абзац в результате из семантики свёрстан на всю доступную
        // ширину, а узел — по ширине строки, поэтому «переполнение» видно и у целой строки.
        assertTrue("'$text' must fit its node", layout.getLineRight(0) <= node.size.width)
    }

    @Test
    @Config(qualifiers = "w360dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `hero shows a long pp value whole beside the rank`() {
        showHero(pp = 12345.67, rank = 7)

        assertWholeOnOneLine("12,345.67")
        assertWholeOnOneLine("#7")
        assertEquals(boundsOf("12,345.67").top, boundsOf("#7").top)
        assertTrue("rank must not overlap pp", boundsOf("12,345.67").right < boundsOf("#7").left)
    }

    @Test
    @Config(qualifiers = "w360dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `hero moves the rank below pp when both do not fit in a row`() {
        showHero(pp = 123456.78, rank = 123456)

        assertWholeOnOneLine("123,456.78")
        assertWholeOnOneLine("#123,456")
        assertTrue("rank must be below pp", boundsOf("#123,456").top >= boundsOf("123,456.78").bottom)
        assertEquals(boundsOf("123,456.78").left, boundsOf("#123,456").left)
    }

    private fun showWithSkills(
        skills: SkillValues = SkillValues(acc = 6100.0, tech = 820.5, pass = 2200.0),
        pp: Double = 8952.28,
        rank: Int = 8960,
        fontScale: Float = 1f,
    ) {
        val stats = checkNotNull(SampleData.alice.stats)
            .copy(accPp = skills.acc, techPp = skills.tech, passPp = skills.pass)
        val player = SampleData.alice.copy(pp = pp, rank = rank, stats = stats)
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BlStatsTheme {
                    val measurer = rememberTextMeasurer()
                    // Один шаг полного размера, замеренный так же, как значение в блоке: без жёстко заданных пикселей.
                    val full = MaterialTheme.typography.headlineLarge.tabularNumbers()
                    fullValueHeightPx = measurer.measure("0", full, softWrap = false).size.height.toFloat()
                    ProfileScreen(
                        state = ProfileUiState(playerId = player.id, player = player),
                        onEvent = {},
                        scores = section,
                    )
                }
            }
        }
    }

    private fun triangleBounds() = composeRule
        .onNode(hasContentDescription("Skill triangle", substring = true), useUnmergedTree = true)
        .fetchSemanticsNode().boundsInRoot

    @Test
    fun `hero shows the skill triangle with its values`() {
        showWithSkills()

        composeRule.onNodeWithContentDescription("Skill triangle: Acc 6,100 pp, Tech 821 pp, Pass 2,200 pp")
            .assertIsDisplayed()
    }

    @Test
    fun `hero hides the skill triangle when all skills are zero`() {
        showWithSkills(skills = SkillValues(0.0, 0.0, 0.0))

        composeRule.onNodeWithContentDescription("Skill triangle", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("8,952.28").assertIsDisplayed()
    }

    @Test
    fun `hero hides the skill triangle while the stats are not loaded`() {
        show(ProfileUiState(playerId = SampleData.alice.id, player = SampleData.alice.copy(stats = null)))

        composeRule.onNodeWithContentDescription("Skill triangle", substring = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w480dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `on a wide screen pp, rank and the triangle share one row`() {
        showWithSkills(pp = 1234.5, rank = 77)

        val triangle = triangleBounds()
        assertTrue("triangle must be left of pp", triangle.right <= boundsOf("1,234.50").left)
        assertTrue("pp must be left of the rank", boundsOf("1,234.50").right <= boundsOf("#77").left)
        assertTrue("pp must be in the triangle row", boundsOf("1,234.50").center.y in triangle.top..triangle.bottom)
        assertEquals(boundsOf("1,234.50").top, boundsOf("#77").top)
    }

    @Test
    @Config(qualifiers = "w411dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `on a typical phone a real player still has the triangle in the same row`() {
        showWithSkills(pp = 8952.29, rank = 8960)

        val triangle = triangleBounds()
        assertTrue("triangle must be left of pp", triangle.right <= boundsOf("8,952.29").left)
        assertTrue("pp must be in the triangle row", boundsOf("8,952.29").center.y in triangle.top..triangle.bottom)
    }

    private fun assertOneRow(pp: String, rank: String) {
        val triangle = triangleBounds()
        assertWholeOnOneLine(pp)
        assertWholeOnOneLine(rank)
        assertTrue("triangle must be left of pp", triangle.right <= boundsOf(pp).left)
        assertTrue("pp must be in the triangle row", boundsOf(pp).center.y in triangle.top..triangle.bottom)
        assertTrue("pp must be left of the rank", boundsOf(pp).right <= boundsOf(rank).left)
        assertEquals(boundsOf(pp).top, boundsOf(rank).top)
    }

    @Test
    @Config(qualifiers = "w411dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a five digit pp and a four digit rank shrink to stay in one row`() {
        showWithSkills(pp = 13828.50, rank = 1641)

        assertOneRow("13,828.50", "#1,641")
    }

    @Test
    @Config(qualifiers = "w411dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `values that fit stay at the full size`() {
        showWithSkills(pp = 999.5, rank = 77)

        assertOneRow("999.50", "#77")
        assertEquals(boundsOf("999.50").height, boundsOf("#77").height, 0.5f)
        // Полный размер: headlineLarge (32sp) в строку выше, чем любой уменьшенный шаг.
        assertTrue("must keep the full size", boundsOf("999.50").height >= fullValueHeightPx - 0.5f)
    }

    @Test
    @Config(qualifiers = "w411dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `shrunk pp and rank share one size`() {
        showWithSkills(pp = 21117.24, rank = 12345)

        assertOneRow("21,117.24", "#12,345")
        assertEquals(boundsOf("21,117.24").height, boundsOf("#12,345").height, 0.5f)
        assertTrue("long values must be smaller than full size", boundsOf("21,117.24").height < fullValueHeightPx - 1f)
    }

    @Test
    @Config(qualifiers = "w360dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `on a narrow screen with a large font the triangle wraps above whole numbers`() {
        showWithSkills(fontScale = 1.3f)

        assertWholeOnOneLine("8,952.28")
        assertWholeOnOneLine("#8,960")
        val triangle = triangleBounds()
        assertTrue("triangle must be above pp", triangle.bottom <= boundsOf("8,952.28").top)
        assertTrue("triangle must be above the rank", triangle.bottom <= boundsOf("#8,960").top)
        val screen = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        assertEquals("triangle must be centred", screen.center.x, triangle.center.x, 2f)
    }

    @Test
    fun `section items follow the stats`() {
        show(ProfileUiState(playerId = SampleData.alice.id, player = SampleData.alice))

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("scores-probe"))

        composeRule.onNodeWithText("scores-probe").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w393dp-h2000dp")
    fun `scores move up when the history is collapsed and the card itself stays in place`() {
        val history = SampleData.rankHistory(SampleData.alice.id).sortedBy { it.timestamp }
        var state by mutableStateOf(
            ProfileUiState(playerId = SampleData.alice.id, player = SampleData.alice, history = history),
        )
        composeRule.setContent {
            BlStatsTheme {
                ProfileScreen(
                    state = state,
                    onEvent = {
                        if (it is ProfileEvent.HistoryExpandedChanged) state = state.copy(historyExpanded = it.expanded)
                    },
                    scores = section,
                )
            }
        }
        composeRule.onNodeWithTag(HISTORY_CHART_TAG).assertDoesNotExist()
        fun cardTop() = composeRule.onNodeWithText("History").fetchSemanticsNode().boundsInRoot.top
        val top = cardTop()
        val collapsed = boundsOf("scores-probe").top

        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithTag(HISTORY_CHART_TAG).assertIsDisplayed()
        val shift = (boundsOf("scores-probe").top - collapsed) / composeRule.density.density
        assertTrue("the chart must push the scores down, was ${shift}dp", shift > 220f)
        assertEquals(top, cardTop(), 0f)

        composeRule.onNodeWithText("History").performTouchInput { click(centerLeft + Offset(20f, 0f)) }
        assertEquals(collapsed, boundsOf("scores-probe").top, 0f)
        assertEquals(top, cardTop(), 0f)
    }

    @Test
    fun `section is hidden when the profile is not found`() {
        show(ProfileUiState(playerId = "0", error = DataError.NotFound))

        composeRule.onNodeWithText("scores-probe").assertDoesNotExist()
    }

    @Test
    fun `cached banner reads as two sentences`() {
        show(ProfileUiState(playerId = SampleData.alice.id, player = SampleData.alice, error = DataError.RateLimited()))

        composeRule.onNodeWithText("Too many requests. Try again in a moment. Showing saved data.").assertIsDisplayed()
    }

    @Test
    fun `error without cache shows shared error state`() {
        val events = mutableListOf<ProfileEvent>()
        show(ProfileUiState(playerId = "0", error = DataError.Network), events::add)

        composeRule.onNodeWithText("No internet connection. Check your network and try again.").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()

        composeRule.waitForIdle()
        assertEquals(listOf<ProfileEvent>(ProfileEvent.Refresh), events)
    }

    @Test
    fun `tapping the pin icon of a pinned profile emits ToggleMyProfile and shows the undo snackbar`() {
        val events = mutableListOf<ProfileEvent>()
        show(stateWithPin(pinned = true), events::add)

        composeRule.onNode(hasContentDescription("Unpin my profile")).performClick()

        composeRule.waitForIdle()
        assertEquals(listOf<ProfileEvent>(ProfileEvent.ToggleMyProfile), events)
        composeRule.onNodeWithText("Profile unpinned").assertIsDisplayed()
        composeRule.onNodeWithText("Undo").assertIsDisplayed()
    }

    @Test
    fun `tapping undo emits ToggleMyProfile again`() {
        val events = mutableListOf<ProfileEvent>()
        show(stateWithPin(pinned = true), events::add)
        composeRule.onNode(hasContentDescription("Unpin my profile")).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Undo").performClick()

        composeRule.waitForIdle()
        assertEquals(listOf<ProfileEvent>(ProfileEvent.ToggleMyProfile, ProfileEvent.ToggleMyProfile), events)
    }

    @Test
    fun `pinning shows no snackbar`() {
        val events = mutableListOf<ProfileEvent>()
        show(stateWithPin(pinned = false), events::add)

        composeRule.onNode(hasContentDescription("Pin as my profile")).performClick()

        composeRule.waitForIdle()
        assertEquals(listOf<ProfileEvent>(ProfileEvent.ToggleMyProfile), events)
        composeRule.onAllNodesWithText("Profile unpinned").assertCountEquals(0)
    }

    @Test
    fun `tap on a clan tag asks to open that clan`() {
        val events = mutableListOf<ProfileEvent>()
        show(stateWithPin(pinned = false), events::add)

        composeRule.onNodeWithText("DEMO").performClick()

        assertEquals(listOf<ProfileEvent>(ProfileEvent.OpenClan("DEMO")), events)
    }

    @Test
    fun `clan tag has a 48dp touch target and an open label`() {
        show(stateWithPin(pinned = false))

        val node = composeRule.onNodeWithText("DEMO").fetchSemanticsNode()
        val density = composeRule.density.density
        assertTrue("clan target is ${node.size.height / density}dp", node.size.height >= 48 * density)
        assertEquals("Open clan", node.config[SemanticsActions.OnClick].label)
    }
}
