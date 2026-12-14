package io.github.nahaichukplaton.blstats.core.designsystem.format

import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class CurrentLocaleTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun readLocale(): Locale {
        var result: Locale? = null
        composeRule.setContent { result = currentLocale() }
        composeRule.waitForIdle()
        return result!!
    }

    @Config(qualifiers = "uk-rUA")
    @Test
    fun `language without a translation formats in English like the UI`() {
        assertEquals("en", readLocale().language)
    }
}
