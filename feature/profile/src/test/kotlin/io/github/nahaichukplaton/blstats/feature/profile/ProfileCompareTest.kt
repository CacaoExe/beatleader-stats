package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePlayerRepository
import io.github.nahaichukplaton.blstats.feature.profile.navigation.ProfileDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val Compare = "Compare with me"
private const val Pin = "Pin as my profile"
private const val Unpin = "Unpin my profile"

/** Обязан поместиться в две строки на любом проверяемом экране. */
private const val Name = "Saber Master"

/** Значок «Compare with me» в шапке чужого профиля. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h852dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileCompareTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val player = SampleData.alice.copy(
        name = Name,
        clans = listOf("BSUA", "CATT", "DEMO").mapIndexed { id, tag -> Clan(id = id, tag = tag, color = "#ffdd00") },
    )
    private var state by mutableStateOf(
        ProfileUiState(playerId = player.id, player = player, compareWithId = SampleData.bob.id),
    )

    private fun show(fontScale: Float = 1f) {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme { ProfileScreen(state = state, onEvent = {}) }
            }
        }
    }

    private fun button(description: String): SemanticsNode =
        composeRule.onNodeWithContentDescription(description).assertIsDisplayed().fetchSemanticsNode()

    private fun name() = composeRule.onNodeWithText(Name)

    private fun assertSideBySide() {
        val compare = button(Compare).touchBoundsInRoot
        val pin = button(Pin).touchBoundsInRoot
        assertEquals(48f, compare.width, 0.5f)
        assertEquals(48f, compare.height, 0.5f)
        assertEquals("the icons must touch, without a gap", compare.right, pin.left, 0.5f)
        assertEquals(compare.top, pin.top, 0.5f)
    }

    private fun assertStacked() {
        val compare = button(Compare).touchBoundsInRoot
        val pin = button(Pin).touchBoundsInRoot
        assertEquals(compare.left, pin.left, 0.5f)
        assertTrue("$compare must be above $pin", compare.bottom <= pin.top + 0.5f)
    }

    private fun assertNameFits(minWidth: Float) {
        val node = name().assertIsDisplayed().fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        // Не hasVisualOverflow: из семантики он верен и у целой строки уже доступной ширины, см. ProfileScreenTest.
        val layout = results.first()
        assertFalse("the name must fit two lines", layout.multiParagraph.didExceedMaxLines)
        assertFalse("the name must not be ellipsized", layout.isLineEllipsized(layout.lineCount - 1))
        // Плотность экрана в тестах 1, поэтому пиксели равны dp. 16 dp — отступ между ником и значками.
        val room = button(Compare).touchBoundsInRoot.left - 16f - node.boundsInRoot.left
        assertTrue("the name has only $room dp", room >= minWidth - 0.5f)
        listOf("BSUA", "CATT", "DEMO").forEach {
            val tag = composeRule.onNodeWithText(it).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("$it must not run under the icons", tag.right <= button(Compare).touchBoundsInRoot.left)
        }
    }

    @Test
    fun `the icons share a row on a usual phone`() {
        show()

        assertSideBySide()
        assertNameFits(minWidth = 161f)
    }

    @Test
    @Config(qualifiers = "w360dp-h852dp")
    fun `the icons share a row on a 360dp screen`() {
        show()

        assertSideBySide()
        assertNameFits(minWidth = 128f)
    }

    @Test
    @Config(qualifiers = "w320dp-h852dp")
    fun `the icons are stacked on a 320dp screen`() {
        show()

        assertStacked()
        assertNameFits(minWidth = 136f)
    }

    @Test
    @Config(qualifiers = "w360dp-h852dp")
    fun `the icons are stacked on a 360dp screen with a large font`() {
        show(fontScale = 2f)

        assertStacked()
        assertNameFits(minWidth = 176f)
    }

    @Test
    @Config(qualifiers = "w320dp-h852dp")
    fun `the icons are stacked on a 320dp screen with a large font`() {
        show(fontScale = 2f)

        assertStacked()
        assertNameFits(minWidth = 136f)
    }

    /** Булавка доигрывает анимацию закрепления, только если её узел остался тем же. */
    private fun assertPinSurvives(fontScale: Float) {
        show(fontScale)
        val before = button(Pin).id

        state = state.copy(isMyProfile = true, compareWithId = null)
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription(Compare).assertDoesNotExist()
        assertEquals(before, button(Unpin).id)
    }

    @Test
    fun `pinning removes the compare icon and keeps the pin`() = assertPinSurvives(fontScale = 1f)

    @Test
    fun `pinning removes the compare icon and keeps the stacked pin`() = assertPinSurvives(fontScale = 2f)

    @Test
    fun `no compare icon when there is nobody to compare with`() {
        state = state.copy(compareWithId = null)
        show()

        button(Pin)
        composeRule.onNodeWithContentDescription(Compare).assertDoesNotExist()
    }

    @Test
    fun `tap compares my player with the opened one in this order`() {
        val pairs = mutableListOf<Pair<String, String>>()
        val viewModel = ProfileViewModel(
            SavedStateHandle(mapOf(ProfileDestination.ARG_PLAYER_ID to SampleData.alice.id)),
            FakePlayerRepository(),
            FakeMyProfileRepository(initialPlayerId = SampleData.bob.id),
            FakePlayerAwardsRepository(),
            FakeListPreferencesRepository(),
        )
        composeRule.setContent {
            BlStatsTheme {
                ProfileRoute(
                    onOpenClan = {},
                    onCompare = { mine, opened -> pairs += mine to opened },
                    scoresSection = { ProfileSection.None },
                    viewModel = viewModel,
                )
            }
        }

        composeRule.onNodeWithContentDescription(Compare).performClick()

        assertEquals(listOf(SampleData.bob.id to SampleData.alice.id), pairs)
    }
}
