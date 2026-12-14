package io.github.nahaichukplaton.blstats.core.designsystem.format

import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class HexColorTest {
    @Test
    fun `parses six digit color with and without hash`() {
        assertEquals(Color(0xFFFFDD00), parseHexColor("#ffdd00"))
        assertEquals(Color(0xFFFFDD00), parseHexColor("FFDD00"))
        assertEquals(Color(0xFF000000), parseHexColor("#000000"))
    }

    @Test
    fun `ignores surrounding whitespace`() {
        assertEquals(Color(0xFF12AB34), parseHexColor("  #12ab34 "))
    }

    @Test
    fun `eight digit color is read as RRGGBBAA and made opaque`() {
        assertEquals(Color(0xFFFFDD00), parseHexColor("#ffdd0080"))
    }

    @Test
    fun `null and garbage give null`() {
        assertNull(parseHexColor(null))
        assertNull(parseHexColor(""))
        assertNull(parseHexColor("#"))
        assertNull(parseHexColor("#fd0"))
        assertNull(parseHexColor("#gggggg"))
        assertNull(parseHexColor("red"))
        assertNull(parseHexColor("#ffdd000"))
        assertNull(parseHexColor("#+fdd00"))
    }
}
