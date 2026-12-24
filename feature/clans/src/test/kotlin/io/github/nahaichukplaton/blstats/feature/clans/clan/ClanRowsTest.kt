package io.github.nahaichukplaton.blstats.feature.clans.clan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.clans.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.clans.SampleClans
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Тексты строк клана. Ширина текста меряется только в NATIVE: в LEGACY Robolectric меряет текст фиктивно. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h800dp")
class ClanRowsTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private val members = MutableStateFlow(page(listOf(SampleData.alice.copy(rank = 0, pp = 0.0))))
    private val maps = MutableStateFlow(page(SampleClans.maps))

    private fun <T : Any> page(items: List<T>): PagingData<T> {
        val idle = LoadState.NotLoading(endOfPaginationReached = true)
        return PagingData.from(items, sourceLoadStates = LoadStates(idle, idle, idle))
    }

    private fun show(tab: ClanTab, width: Dp, fontScale: Float) {
        val state = ClanUiState(
            tag = "UKR",
            header = ClanHeader.Loaded(SampleClans.ukrDetails),
            history = emptyList(),
            tab = tab,
        )
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BlStatsTheme {
                    Box(Modifier.width(width)) {
                        ClanScreen(
                            state = state,
                            members = if (tab == ClanTab.Members) members.collectAsLazyPagingItems() else null,
                            maps = if (tab == ClanTab.Maps) maps.collectAsLazyPagingItems() else null,
                            onEvent = {},
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `a member without a rank gets a dash`() {
        show(ClanTab.Members, width = 393.dp, fontScale = 1f)

        composeRule.onNodeWithText("#— · 0.00pp", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `stars of a clan map move to their own line on 320dp at font scale 2`() {
        show(ClanTab.Maps, width = 320.dp, fontScale = 2f)

        val badge = "Expert+ · 10.20★"
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(badge))
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(badge, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertEquals("Expert+\n10.20★", layout.layoutInput.text.text)
        repeat(layout.lineCount) { line ->
            val needed = layout.getLineRight(line) - layout.getLineLeft(line)
            assertTrue("line $line needs $needed px, has ${layout.size.width}", needed <= layout.size.width)
        }
    }
}
