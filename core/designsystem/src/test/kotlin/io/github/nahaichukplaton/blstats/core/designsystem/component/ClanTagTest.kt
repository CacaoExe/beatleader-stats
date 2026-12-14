package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.ui.graphics.Color
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PanelBlack
import io.github.nahaichukplaton.blstats.core.designsystem.theme.contrastRatio
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ClanTagTest {
    @Test
    fun darkBlueIsLightenedUntilReadable() {
        val blue = Color(0xFF0000FF)
        assertTrue(contrastRatio(blue, PanelBlack) < 4.5f)

        val result = readableOn(blue, PanelBlack)

        assertTrue(contrastRatio(result, PanelBlack) >= 4.5f, "$result on $PanelBlack")
    }

    @Test
    fun readableColorIsReturnedAsIs() {
        val yellow = Color(0xFFFFD54F)

        assertEquals(yellow, readableOn(yellow, PanelBlack))
    }
}
