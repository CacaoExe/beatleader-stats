package io.github.nahaichukplaton.blstats.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
class SettingsAboutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(uriHandler: UriHandler) {
        composeRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                Column { AboutSection(versionName = "1.0") }
            }
        }
    }

    @Test
    fun `a link opens through the uri handler`() {
        val opened = mutableListOf<String>()
        show(
            object : UriHandler {
                override fun openUri(uri: String) {
                    opened += uri
                }
            },
        )

        composeRule.onNodeWithText("BeatSaver").performClick()

        assertEquals(listOf("https://beatsaver.com"), opened)
    }

    @Test
    fun `the privacy policy row opens the published policy`() {
        val opened = mutableListOf<String>()
        show(
            object : UriHandler {
                override fun openUri(uri: String) {
                    opened += uri
                }
            },
        )

        composeRule.onNodeWithText("Privacy policy").assertIsDisplayed().performClick()

        assertEquals(listOf("https://bruhthergg.github.io/blstats-privacy/privacy-policy"), opened)
    }

    @Test
    fun `a link without a browser shows a message instead of crashing`() {
        show(
            object : UriHandler {
                override fun openUri(uri: String) = throw IllegalArgumentException("no browser")
            },
        )

        composeRule.onNodeWithText("BeatLeader").performClick()

        assertEquals("Can’t open the link", ShadowToast.getTextOfLatestToast())
        composeRule.onNodeWithText("BeatLeader").assertExists()
    }

    @Test
    fun `the privacy note names the data the app sends and no longer claims it stays on the device`() {
        show(NoOpUriHandler)

        composeRule.onNodeWithText(
            "No account, ads or analytics. To load stats, the app sends player IDs and " +
                "search text to BeatLeader, and map IDs to BeatSaver.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("stays on this device", substring = true).assertDoesNotExist()
    }

    private object NoOpUriHandler : UriHandler {
        override fun openUri(uri: String) = Unit
    }
}
