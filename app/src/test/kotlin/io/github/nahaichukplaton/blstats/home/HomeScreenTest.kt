package io.github.nahaichukplaton.blstats.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val RealTileWidth = 158.dp

@RunWith(RobolectricTestRunner::class)
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun items(n: Int, subtitle: String? = null, onClick: () -> Unit = {}) =
        (1..n).map { HomeTileItem("T$it", R.drawable.ic_home_leaderboard, subtitle, onClick) }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    fun sixTilesFitWithoutScrolling() {
        composeRule.setContent {
            BlStatsTheme { Box(Modifier.fillMaxSize()) { HomeTileGrid(items(6)) } }
        }
        composeRule.onNodeWithText("T6").assertIsDisplayed()
    }

    @Test
    fun tilesAreSquare() {
        composeRule.setContent {
            BlStatsTheme {
                Row(Modifier.fillMaxWidth()) {
                    HomeTile("A", R.drawable.ic_home_leaderboard, {}, Modifier.weight(1f).testTag("a"))
                    HomeTile("B", R.drawable.ic_home_leaderboard, {}, Modifier.weight(1f).testTag("b"))
                }
            }
        }
        listOf("a", "b").forEach {
            val r = composeRule.onNodeWithTag(it).getBoundsInRoot()
            assertTrue("tile $it has no size", (r.right - r.left).value > 0f)
            assertEquals((r.right - r.left).value, (r.bottom - r.top).value, 1f)
        }
    }

    @Test
    fun tileClickCallsOnClick() {
        var clicks = 0
        composeRule.setContent {
            BlStatsTheme { HomeTile("A", R.drawable.ic_home_leaderboard, { clicks++ }, Modifier.testTag("a")) }
        }
        composeRule.onNodeWithTag("a")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun pinnedNamesShownAsSubtitle() {
        composeRule.setContent {
            BlStatsTheme { HomeScreen(HomeUiState(PinnedComparisonLabel("Alice", "Bob")), {}) }
        }
        composeRule.onNodeWithText("Alice vs Bob").assertIsDisplayed()
        composeRule.onNodeWithText("Compare").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun leaderboardAndClansShareFirstRowThenFollowsPairThenCompare() {
        composeRule.setContent { BlStatsTheme { HomeScreen(HomeUiState(), {}) } }
        val leaderboard = composeRule.onNodeWithText("Leaderboard").getBoundsInRoot()
        val clans = composeRule.onNodeWithText("Clans").getBoundsInRoot()
        val compare = composeRule.onNodeWithText("Compare").getBoundsInRoot()
        val follows = composeRule.onNodeWithText("Following and followers").getBoundsInRoot()
        val activity = composeRule.onNodeWithText("Followed activity").getBoundsInRoot()
        val rowWidth = 360f - 32f
        val half = (rowWidth - 12f) / 2f
        assertEquals(leaderboard.top.value, clans.top.value, 1f)
        assertEquals(half, (leaderboard.right - leaderboard.left).value, 1f)
        assertEquals(half, (clans.right - clans.left).value, 1f)
        assertTrue("leaderboard not left of clans", leaderboard.right <= clans.left)
        assertEquals(follows.top.value, activity.top.value, 1f)
        assertEquals(half, (follows.right - follows.left).value, 1f)
        assertEquals(half, (activity.right - activity.left).value, 1f)
        assertTrue("follows row not below the first row", follows.top >= leaderboard.bottom)
        assertTrue("follows not left of activity", follows.right <= activity.left)
        assertEquals(rowWidth, (compare.right - compare.left).value, 1f)
        assertTrue("compare not below follows", compare.top >= follows.bottom)
        assertTrue("compare not below activity", compare.top >= activity.bottom)
        assertEquals((leaderboard.bottom - leaderboard.top).value, (follows.bottom - follows.top).value, 1f)
    }

    @Test
    @Config(qualifiers = "w411dp-h600dp")
    fun wholeGridFitsOnAPhoneWithoutScrolling() {
        composeRule.setContent { BlStatsTheme { HomeScreen(HomeUiState(), {}) } }
        val compare = composeRule.onNodeWithText("Compare").getBoundsInRoot()
        assertTrue("grid bottom ${compare.bottom} does not fit in 600dp", compare.bottom.value <= 600f - 16f)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun leaderboardAndClansTilesSendEvents() {
        val events = mutableListOf<HomeEvent>()
        composeRule.setContent { BlStatsTheme { HomeScreen(HomeUiState(), { events += it }) } }
        composeRule.onNodeWithText("Clans").performClick()
        composeRule.onNodeWithText("Leaderboard").performClick()
        assertEquals(listOf(HomeEvent.OpenClans, HomeEvent.OpenLeaderboard), events)
    }

    @Test
    fun followedActivityTileSendsEvent() {
        val events = mutableListOf<HomeEvent>()
        composeRule.setContent { BlStatsTheme { HomeScreen(HomeUiState(), { events += it }) } }
        composeRule.onNodeWithText("Followed activity").performClick()
        assertEquals(listOf<HomeEvent>(HomeEvent.OpenFollowedActivity), events)
    }

    @Test
    fun noSubtitleWithoutPinnedPair() {
        composeRule.setContent { BlStatsTheme { HomeScreen(HomeUiState(), {}) } }
        composeRule.onNodeWithText("Compare").assertIsDisplayed()
        composeRule.onNodeWithText("vs", substring = true).assertDoesNotExist()
    }

    @Test
    fun longSubtitleKeepsTileSquare() {
        composeRule.setContent {
            BlStatsTheme {
                HomeTile(
                    "Following and followers",
                    R.drawable.ic_home_follows,
                    {},
                    Modifier.width(RealTileWidth).testTag("a"),
                    subtitle = "x".repeat(80),
                )
            }
        }
        val r = composeRule.onNodeWithTag("a").getBoundsInRoot()
        assertEquals(RealTileWidth.value, r.right.value - r.left.value, 1f)
        assertEquals(RealTileWidth.value, r.bottom.value - r.top.value, 1f)
    }

    @Test
    fun largeFontKeepsIconInsideTile() {
        composeRule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 1.3f)) {
                BlStatsTheme {
                    HomeTile(
                        "Following and followers",
                        R.drawable.ic_home_follows,
                        {},
                        Modifier.width(RealTileWidth).testTag("a"),
                        subtitle = "x".repeat(80),
                    )
                }
            }
        }
        val tile = composeRule.onNodeWithTag("a").getBoundsInRoot()
        val icon = composeRule.onNodeWithTag("tile-icon", useUnmergedTree = true).getBoundsInRoot()
        assertEquals(RealTileWidth.value, tile.right.value - tile.left.value, 1f)
        assertEquals(RealTileWidth.value, tile.bottom.value - tile.top.value, 1f)
        assertTrue("icon $icon outside tile $tile", contains(tile, icon))
    }

    @Test
    fun tileColumnsGrowWithWidth() {
        assertEquals(2, tileColumns(360.dp))
        assertEquals(2, tileColumns(411.dp))
        assertTrue(tileColumns(800.dp) >= 4)
        assertTrue(tileColumns(1000.dp) > tileColumns(800.dp))
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp")
    fun landscapeShowsTileContentWithoutScrolling() {
        composeRule.setContent {
            BlStatsTheme { Box(Modifier.fillMaxSize()) { HomeTileGrid(items(3)) } }
        }
        composeRule.onNodeWithText("T1").assertIsDisplayed()
        composeRule.onAllNodesWithTag("tile-icon", useUnmergedTree = true)[0].assertIsDisplayed()
        val r = composeRule.onNodeWithText("T1").getBoundsInRoot()
        assertTrue("tile too tall: $r", (r.bottom - r.top) < 200.dp)
    }

    private fun contains(outer: DpRect, inner: DpRect) =
        inner.left >= outer.left && inner.top >= outer.top && inner.right <= outer.right && inner.bottom <= outer.bottom
}
