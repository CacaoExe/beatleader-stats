package io.github.nahaichukplaton.blstats.feature.maps.list

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMapCatalogRepository
import io.github.nahaichukplaton.blstats.feature.maps.DrainMainLooper
import io.github.nahaichukplaton.blstats.feature.maps.assertNotCut
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapListDestination
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Фильтр, сортировка и карточка звёзд с настоящей шириной текста. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-h640dp")
class MapListLargeFontTest {
    @get:Rule(order = 0)
    val drainMainLooper = DrainMainLooper()

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    private var shapes by mutableStateOf(AllShapes.first())
    private var fontScale by mutableFloatStateOf(2f)

    private fun start() {
        val viewModel = MapListViewModel(
            SavedStateHandle(mapOf(MapListDestination.ARG_SECTION to MapListSection.Ranked.name)),
            FakeMapCatalogRepository(),
            FakeListPreferencesRepository(),
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                BlStatsTheme(shapes = shapes) { MapListRoute(onOpenMap = {}, viewModel = viewModel) }
            }
        }
        composeRule.waitForIdle()
    }

    private fun type(text: String) {
        composeRule.onNode(hasSetTextAction()).performTextInput(text)
        composeRule.waitForIdle()
    }

    @Test
    fun `nothing is cut on a narrow screen with a large font`() {
        start()
        composeRule.onNodeWithText("★ Any stars").performClick()

        AllShapes.forEach { next ->
            composeRule.runOnIdle { shapes = next }
            listOf("★ Any stars", "Sort by: Newest", "Stars", "Any difficulty in this range", "Reset")
                .forEach { composeRule.assertNotCut(it) }
            composeRule.onNode(hasContentDescription("Range start")).performScrollTo().assertIsDisplayed()
            composeRule.onNode(hasContentDescription("Range end")).assertIsDisplayed()
        }

        type("neon")
        composeRule.assertNotCut("Best matches first")
        // Перенеслась под фильтр — стоит у левого края списка.
        assertEquals(16f, composeRule.onNodeWithText("Best matches first").getBoundsInRoot().left.value, 0.5f)
    }

    @Test
    fun `search order stands at the right edge next to the filter`() {
        fontScale = 1f
        start()
        type("neon")

        assertEquals(304f, composeRule.onNodeWithText("Best matches first").getBoundsInRoot().right.value, 0.5f)
    }

    @Test
    fun `rows stay in place when the sort gives way to the search order`() {
        start()
        composeRule.onNodeWithText("★ Any stars").performClick()

        listOf(1f, 1.15f, 1.3f, 2f).forEach { scale ->
            composeRule.runOnIdle { fontScale = scale }
            val before = composeRule.onNodeWithText("Stars").getBoundsInRoot().top
            // Один символ: само поле поиска не растёт из-за текста.
            type("n")
            val field = composeRule.onNode(hasSetTextAction()).getBoundsInRoot()
            val searching = composeRule.onNodeWithText("Stars").getBoundsInRoot().top
            composeRule.onNode(hasSetTextAction()).performTextClearance()
            composeRule.waitForIdle()
            val empty = composeRule.onNode(hasSetTextAction()).getBoundsInRoot()

            assertEquals("font $scale", (before - empty.bottom).value, (searching - field.bottom).value, 0.5f)
        }
    }
}
