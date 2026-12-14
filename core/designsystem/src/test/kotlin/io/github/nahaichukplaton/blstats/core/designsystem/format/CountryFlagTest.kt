package io.github.nahaichukplaton.blstats.core.designsystem.format

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CountryFlagTest {
    @Test
    fun `two letter code becomes a flag emoji`() {
        assertEquals("🇺🇦", countryFlagEmoji("UA"))
        assertEquals("🇺🇸", countryFlagEmoji("US"))
    }

    @Test
    fun `code is case insensitive and trimmed`() {
        assertEquals(countryFlagEmoji("UA"), countryFlagEmoji("ua"))
        assertEquals(countryFlagEmoji("UA"), countryFlagEmoji(" Ua "))
    }

    @Test
    fun `anything that is not a two letter code gives empty string`() {
        assertEquals("", countryFlagEmoji(""))
        assertEquals("", countryFlagEmoji("U"))
        assertEquals("", countryFlagEmoji("UKR"))
        assertEquals("", countryFlagEmoji("not set"))
        assertEquals("", countryFlagEmoji("U1"))
        assertEquals("", countryFlagEmoji("ЯЯ"))
    }
}
