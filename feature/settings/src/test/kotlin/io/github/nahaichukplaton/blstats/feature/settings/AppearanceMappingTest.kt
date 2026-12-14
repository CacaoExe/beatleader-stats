package io.github.nahaichukplaton.blstats.feature.settings

import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllPalettes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.AllShapes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AppearanceMappingTest {
    @Test
    fun `every colour choice has its own palette and every palette can be chosen`() {
        val palettes = ThemeChoice.entries.map { it.palette() }

        assertEquals(palettes.size, palettes.toSet().size)
        assertEquals(AllPalettes.toSet(), palettes.toSet())
        assertEquals(AllPalettes.size, palettes.size)
    }

    @Test
    fun `every button choice has its own shapes and all shapes can be chosen`() {
        val shapes = ButtonShapeChoice.entries.map { it.shapes() }

        assertEquals(shapes.size, shapes.toSet().size)
        assertEquals(AllShapes.toSet(), shapes.toSet())
        assertEquals(AllShapes.size, shapes.size)
    }
}
