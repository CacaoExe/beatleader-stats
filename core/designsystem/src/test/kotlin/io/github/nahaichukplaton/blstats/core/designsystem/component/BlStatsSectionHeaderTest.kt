package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BlStatsSectionHeaderTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `header is exposed as a heading`() {
        composeRule.setContent {
            BlStatsTheme(palette = SaberPalette) {
                BlStatsSectionHeader(text = "Details")
            }
        }

        composeRule.onNodeWithText("Details")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }
}
