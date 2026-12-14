package io.github.nahaichukplaton.blstats.feature.scores.details

import io.github.nahaichukplaton.blstats.feature.scores.R
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ModifierLabelsTest {
    @Test
    fun `known code maps to a label, unknown to null`() {
        assertEquals(R.string.modifier_pm, modifierLabelRes("PM"))
        listOf("DA", "FS", "SS", "SF", "GN", "NA", "NB", "NF", "NO", "PM", "SC", "SA").forEach {
            assertNotNull(modifierLabelRes(it), it)
        }
        assertNull(modifierLabelRes("ZZ"))
        assertNull(modifierLabelRes(""))
    }

    @Test
    fun `unknown code is shown as is and never as an empty string`() {
        val labels = modifierLabels(listOf("PM", "ZZ")) { "res$it" }

        assertEquals(listOf("res${R.string.modifier_pm}", "ZZ"), labels)
    }

    @Test
    fun `empty modifiers produce no labels`() {
        assertEquals(emptyList<String>(), modifierLabels(emptyList()) { "res$it" })
    }
}
