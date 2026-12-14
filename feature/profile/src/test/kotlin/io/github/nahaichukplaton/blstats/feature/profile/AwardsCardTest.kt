package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.Achievement
import io.github.nahaichukplaton.blstats.core.model.Badge
import io.github.nahaichukplaton.blstats.core.model.PlayerAwards
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class AwardsCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val opened = mutableListOf<String>()
    private val uriHandler = object : UriHandler {
        override fun openUri(uri: String) {
            opened += uri
        }
    }

    private fun badge(id: Int, link: String? = "https://beatleader.com/e/$id") =
        Badge(id, "Badge $id", "https://cdn/$id.png", link, Instant.EPOCH)

    private fun achievement(id: Int, levelName: String = "Rookie", name: String = "Ranked Week $id") =
        Achievement(id, name, "Description $id", null, 2, 5, levelName, Instant.EPOCH)

    private fun showCard(awards: PlayerAwards, fontScale: Float = 1f) {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalUriHandler provides uriHandler,
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
            ) {
                BlStatsTheme { AwardsCard(awards = awards) }
            }
        }
    }

    private fun assertTouchHeightAtLeast48(node: SemanticsNodeInteraction) {
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val minPx = 48 * composeRule.density.density
        assertTrue("height ${bounds.height} must be >= $minPx px", bounds.height >= minPx - 0.5f)
    }

    private fun showScreen(awards: PlayerAwards) {
        val state = ProfileUiState(playerId = SampleData.alice.id, player = SampleData.alice, awards = awards)
        composeRule.setContent {
            BlStatsTheme {
                ProfileScreen(
                    state = state,
                    onEvent = {},
                    scores = ProfileSection(refresh = {}, items = {}),
                )
            }
        }
    }

    @Test
    fun `card shows badges and achievements under the combined title`() {
        showCard(PlayerAwards(listOf(badge(1)), listOf(achievement(1))))

        composeRule.onNodeWithText("Badges & achievements").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Badge 1").assertIsDisplayed()
        composeRule.onNodeWithText("Ranked Week 1").assertIsDisplayed()
        composeRule.onNodeWithText("Rookie").assertIsDisplayed()
    }

    @Test
    fun `title is only badges when there are no achievements`() {
        showCard(PlayerAwards(listOf(badge(1)), emptyList()))

        composeRule.onNodeWithText("Badges").assertIsDisplayed()
        composeRule.onNodeWithText("Badges & achievements").assertDoesNotExist()
    }

    @Test
    fun `title is only achievements when there are no badges`() {
        showCard(PlayerAwards(emptyList(), listOf(achievement(1))))

        composeRule.onNodeWithText("Achievements").assertIsDisplayed()
        composeRule.onNodeWithText("Badges & achievements").assertDoesNotExist()
    }

    @Test
    fun `level is shown as a fraction when the level has no name`() {
        showCard(PlayerAwards(emptyList(), listOf(achievement(1, levelName = ""))))

        composeRule.onNodeWithText("Level 2/5").assertIsDisplayed()
    }

    @Test
    fun `profile screen hides the card when there are no awards`() {
        showScreen(PlayerAwards())

        composeRule.onNodeWithText("Achievements").assertDoesNotExist()
        composeRule.onNodeWithText("Badges").assertDoesNotExist()
        composeRule.onNodeWithText("Badges & achievements").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w400dp-h3000dp")
    fun `profile screen shows the card between details and history`() {
        showScreen(PlayerAwards(listOf(badge(1)), listOf(achievement(1))))

        composeRule.onNodeWithText("Badges & achievements").assertExists()
        val awardsTop = composeRule.onNodeWithText("Badges & achievements").fetchSemanticsNode().boundsInRoot.top
        val historyTop = composeRule.onNodeWithText("History").fetchSemanticsNode().boundsInRoot.top
        assertTrue("awards card must go before History", awardsTop < historyTop)
    }

    @Test
    fun `tapping a badge shows its description and opens the link`() {
        showCard(PlayerAwards(listOf(badge(1)), emptyList()))

        composeRule.onNodeWithContentDescription("Badge 1").performClick()
        composeRule.onNodeWithText("Open").performClick()

        assertEquals(listOf("https://beatleader.com/e/1"), opened)
        composeRule.onNodeWithText("Close").assertDoesNotExist()
    }

    @Test
    fun `badge without a link has no open action`() {
        showCard(PlayerAwards(listOf(badge(1, link = null)), emptyList()))

        composeRule.onNodeWithContentDescription("Badge 1").performClick()

        // Описание значка видно в тексте окна; на самом значке оно лежит в contentDescription, а не в тексте.
        composeRule.onNodeWithText("Badge 1").assertIsDisplayed()
        composeRule.onNodeWithText("Open").assertDoesNotExist()
    }

    @Test
    fun `tapping an achievement shows its description`() {
        showCard(PlayerAwards(emptyList(), listOf(achievement(1))))

        composeRule.onNodeWithText("Ranked Week 1").performClick()

        composeRule.onNodeWithText("Description 1").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("Description 1").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `badges wrap and nothing is clipped at 360dp with large font`() {
        val badges = (1..8).map { badge(it) }
        val longName = "A very long achievement name that has to wrap onto several lines"
        val awards = PlayerAwards(
            badges = badges,
            achievements = listOf(achievement(1, levelName = "Poll Participant of the year", name = longName)),
        )
        showCard(awards, 1.3f)

        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val bounds = badges.map {
            composeRule.onNodeWithContentDescription(it.description).fetchSemanticsNode().boundsInRoot
        }
        assertTrue("badges must wrap onto several rows", bounds.map { it.top }.distinct().size > 1)
        bounds.forEach {
            assertTrue("badge $it must stay inside $root", it.left >= root.left && it.right <= root.right)
        }
        val name = composeRule.onNodeWithText(longName).fetchSemanticsNode().boundsInRoot
        assertTrue("name must fit the width", name.left >= root.left && name.right <= root.right)
        composeRule.onNodeWithText("Poll Participant of the year").assertIsDisplayed()
    }

    @Test
    fun `only https links get an open action`() {
        val links = listOf(
            "http://beatleader.com/e/1",
            "intent://x#Intent;end",
            "file:///sdcard/a",
            "javascript:alert(1)",
        )
        val badges = links.mapIndexed { index, link -> badge(index + 1, link = link) }
        showCard(PlayerAwards(badges, emptyList()))

        badges.forEach {
            composeRule.onNodeWithContentDescription(it.description).performClick()
            composeRule.onNodeWithText("Close").assertIsDisplayed()
            composeRule.onNodeWithText("Open").assertDoesNotExist()
            composeRule.onNodeWithText("Close").performClick()
        }
        assertTrue(opened.isEmpty())
    }

    @Test
    fun `https scheme is matched ignoring case`() {
        showCard(PlayerAwards(listOf(badge(1, link = "HTTPS://beatleader.com/e/1")), emptyList()))

        composeRule.onNodeWithContentDescription("Badge 1").performClick()
        composeRule.onNodeWithText("Open").performClick()

        assertEquals(listOf("HTTPS://beatleader.com/e/1"), opened)
    }

    @Test
    fun `failed open shows a message and closes the dialog`() {
        val failing = object : UriHandler {
            override fun openUri(uri: String) = throw IllegalArgumentException("no browser")
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides failing) {
                BlStatsTheme { AwardsCard(awards = PlayerAwards(listOf(badge(1)), emptyList())) }
            }
        }

        composeRule.onNodeWithContentDescription("Badge 1").performClick()
        composeRule.onNodeWithText("Open").performClick()

        assertEquals("Can’t open the link", ShadowToast.getTextOfLatestToast())
        composeRule.onNodeWithText("Close").assertDoesNotExist()
    }

    @Test
    fun `badge and achievement touch targets are at least 48dp`() {
        showCard(PlayerAwards(listOf(badge(1)), listOf(achievement(1))))

        assertTouchHeightAtLeast48(composeRule.onNodeWithContentDescription("Badge 1"))
        assertTouchHeightAtLeast48(composeRule.onNodeWithText("Ranked Week 1"))
    }

    @Test
    fun `badge with a blank description does not open a dialog`() {
        val blank = Badge(1, "", "https://cdn/1.png", "https://beatleader.com/e/1", Instant.EPOCH)
        showCard(PlayerAwards(listOf(blank), emptyList()))

        composeRule.onAllNodes(hasClickAction()).assertCountEquals(0)
        composeRule.onNodeWithText("Open").assertDoesNotExist()
        composeRule.onNodeWithText("Close").assertDoesNotExist()
    }

    @Test
    fun `open dialog survives recreation`() {
        val tester = StateRestorationTester(composeRule)
        tester.setContent {
            BlStatsTheme { AwardsCard(awards = PlayerAwards(emptyList(), listOf(achievement(1), achievement(2)))) }
        }

        composeRule.onNodeWithText("Ranked Week 2").performClick()
        composeRule.onNodeWithText("Description 2").assertIsDisplayed()
        tester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Description 2").assertIsDisplayed()
        composeRule.onNodeWithText("Description 1").assertDoesNotExist()
    }

    @Test
    fun `restored dialog closes when its award is gone`() {
        val awards = mutableStateOf(PlayerAwards(emptyList(), listOf(achievement(1), achievement(2))))
        val tester = StateRestorationTester(composeRule)
        tester.setContent { BlStatsTheme { AwardsCard(awards = awards.value) } }

        composeRule.onNodeWithText("Ranked Week 2").performClick()
        awards.value = PlayerAwards(emptyList(), listOf(achievement(1)))
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Description 2").assertDoesNotExist()
        composeRule.onNodeWithText("Close").assertDoesNotExist()
    }
}
