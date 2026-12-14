package io.github.nahaichukplaton.blstats.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class DifficultyTest {
    @Test
    fun `parses numeric api values`() {
        assertEquals(Difficulty.Easy, Difficulty.fromApiValue(1))
        assertEquals(Difficulty.Normal, Difficulty.fromApiValue(3))
        assertEquals(Difficulty.Hard, Difficulty.fromApiValue(5))
        assertEquals(Difficulty.Expert, Difficulty.fromApiValue(7))
        assertEquals(Difficulty.ExpertPlus, Difficulty.fromApiValue(9))
    }

    @Test
    fun `unknown numeric value gives null`() {
        assertNull(Difficulty.fromApiValue(2))
        assertNull(Difficulty.fromApiValue(0))
    }

    @Test
    fun `parses api names ignoring case`() {
        assertEquals(Difficulty.ExpertPlus, Difficulty.fromApiName("ExpertPlus"))
        assertEquals(Difficulty.ExpertPlus, Difficulty.fromApiName("expertplus"))
        assertEquals(Difficulty.Easy, Difficulty.fromApiName("EASY"))
    }

    @Test
    fun `unknown name gives null`() {
        // API не принимает "Expert+" в пути, см. docs/api-notes.md.
        assertNull(Difficulty.fromApiName("Expert+"))
        assertNull(Difficulty.fromApiName(""))
    }

    @Test
    fun `api name is the path segment`() {
        assertEquals("ExpertPlus", Difficulty.ExpertPlus.apiName)
    }
}
