package io.github.nahaichukplaton.blstats.feature.highlights

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakePreviewRepository
import io.github.nahaichukplaton.blstats.feature.highlights.navigation.HighlightDestination
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val OpenFailed = "Can’t open the link"

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h800dp")
class HighlightRouteTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(uriHandler: UriHandler) {
        val viewModel = HighlightViewModel(
            SavedStateHandle(
                mapOf(
                    HighlightDestination.ARG_SCORE_ID to 77L,
                    HighlightDestination.ARG_MAP_HASH to SampleData.maps.first().hash,
                ),
            ),
            FakePreviewRepository(),
        )
        composeRule.setContent {
            // В режиме превью просмотрщик рисует заглушку вместо WebView.
            CompositionLocalProvider(LocalUriHandler provides uriHandler, LocalInspectionMode provides true) {
                BlStatsTheme { HighlightRoute(viewModel = viewModel) }
            }
        }
    }

    @Test
    fun `a link that nothing can open shows a message`() {
        show(
            object : UriHandler {
                override fun openUri(uri: String) = throw IllegalArgumentException("no browser")
            },
        )

        composeRule.onNodeWithText("Open in browser").performClick()

        composeRule.onNodeWithText(OpenFailed).assertIsDisplayed()
    }

    @Test
    fun `an opened link shows no message`() {
        val opened = mutableListOf<String>()
        show(
            object : UriHandler {
                override fun openUri(uri: String) {
                    opened += uri
                }
            },
        )

        composeRule.onNodeWithText("Open in browser").performClick()

        assertEquals(1, opened.size)
        composeRule.onNodeWithText(OpenFailed).assertDoesNotExist()
    }
}
