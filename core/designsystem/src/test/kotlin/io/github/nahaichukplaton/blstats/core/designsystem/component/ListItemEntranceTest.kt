package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListItemEntranceTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun advanceFrames(count: Int) {
        repeat(count) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode()
        }
    }

    private fun alpha(key: String) =
        composeRule.onNodeWithTag(listItemEntranceTag(key)).fetchSemanticsNode().config[ListItemEntranceAlphaKey]()

    private fun show(keys: androidx.compose.runtime.MutableState<List<String>>) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val tracker = rememberListItemEntranceTracker("scope")
            tracker.retain(keys.value)
            LazyColumn {
                items(keys.value, key = { it }) { key ->
                    ListItemEntrance(
                        key = key,
                        index = keys.value.indexOf(key),
                        tracker = tracker,
                        modifier = Modifier.height(40.dp),
                    ) { Text(key) }
                }
            }
        }
    }

    @Test
    fun `a new row starts transparent and reaches full opacity`() {
        show(mutableStateOf(listOf("a")))

        advanceFrames(1)
        assertTrue(alpha("a") < 1f)

        advanceFrames(SETTLE_FRAMES)
        assertEquals(1f, alpha("a"), 0.001f)
    }

    @Test
    fun `a shown row does not restart when a new row is inserted above`() {
        val keys = mutableStateOf(listOf("a"))
        show(keys)
        advanceFrames(SETTLE_FRAMES)

        keys.value = listOf("new", "a")
        advanceFrames(1)

        assertEquals(1f, alpha("a"), 0.001f)
        assertTrue(alpha("new") < 1f)

        advanceFrames(SETTLE_FRAMES)
        assertEquals(1f, alpha("new"), 0.001f)
        assertEquals(1f, alpha("a"), 0.001f)
    }

    private companion object {
        const val SETTLE_FRAMES = 60
    }
}

@RunWith(RobolectricTestRunner::class)
class ListItemEntranceNoMotionTest {
    @get:Rule
    val composeRule = createComposeRule(effectContext = NoMotion)

    private object NoMotion : MotionDurationScale {
        override val scaleFactor: Float = 0f
    }

    @Test
    fun `animations off show a new row at once without advancing the clock`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val tracker = rememberListItemEntranceTracker("scope")
            LazyColumn {
                items(listOf("a", "b")) { key ->
                    ListItemEntrance(
                        key = key,
                        index = if (key == "a") 0 else 1,
                        tracker = tracker,
                        modifier = Modifier.height(40.dp),
                    ) { Text(key) }
                }
            }
        }

        val alphas = listOf("a", "b").map {
            composeRule.onNodeWithTag(listItemEntranceTag(it)).fetchSemanticsNode().config[ListItemEntranceAlphaKey]()
        }

        assertEquals(listOf(1f, 1f), alphas)
    }
}
