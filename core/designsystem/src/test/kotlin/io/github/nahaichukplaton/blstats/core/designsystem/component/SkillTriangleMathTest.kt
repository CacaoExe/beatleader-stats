package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SkillTriangleMathTest {
    private val typical = SkillValues(acc = 7116.78, tech = 901.18, pass = 934.32)

    private fun assertOffset(expected: Offset, actual: Offset) {
        assertEquals(expected.x, actual.x, EPS)
        assertEquals(expected.y, actual.y, EPS)
    }

    @Test
    fun `a typical player keeps the reference scale`() {
        assertEquals(1.0, typical.scale, 0.0)
        assertEquals(7116.78 / 14500, normalizedSkill(typical.acc, SkillAccMax, 1.0), 1e-9)
        assertEquals(901.18 / 1200, normalizedSkill(typical.tech, SkillTechMax, 1.0), 1e-9)
        assertEquals(934.32 / 3000, normalizedSkill(typical.pass, SkillPassMax, 1.0), 1e-9)
    }

    @Test
    fun `a value above the reference max stretches the scale of the whole triangle`() {
        val strong = SkillValues(acc = 7116.78, tech = 2400.0, pass = 934.32)

        assertEquals(2.0, skillAxisScale(2400.0, SkillTechMax), 1e-9)
        assertEquals(2.0, strong.scale, 1e-9)
        // Tech заполняет ось ровно, остальные сжимаются вдвое.
        assertEquals(1.0, normalizedSkill(strong.tech, SkillTechMax, strong.scale), 1e-9)
        assertEquals(7116.78 / (14500 * 2), normalizedSkill(strong.acc, SkillAccMax, strong.scale), 1e-9)
    }

    @Test
    fun `the largest axis scale wins`() {
        val skills = SkillValues(acc = 29_000.0, tech = 3600.0, pass = 3000.0)

        assertEquals(3.0, skills.scale, 1e-9)
    }

    @Test
    fun `all zeros has no skills and sits in the centre`() {
        val zero = SkillValues(0.0, 0.0, 0.0)

        assertFalse(zero.hasSkills)
        assertTrue(typical.hasSkills)
        assertTrue(SkillValues(0.0, 0.0, 1.0).hasSkills)
        val vertices = skillVertices(zero)
        assertOffset(SkillCentroid, vertices.tech)
        assertOffset(SkillCentroid, vertices.acc)
        assertOffset(SkillCentroid, vertices.pass)
    }

    @Test
    fun `two players share the larger scale`() {
        val weak = SkillValues(acc = 5000.0, tech = 600.0, pass = 1000.0)
        val strong = SkillValues(acc = 7000.0, tech = 2400.0, pass = 1000.0)

        assertEquals(2.0, sharedSkillScale(weak, strong), 1e-9)
        assertEquals(sharedSkillScale(weak, strong), sharedSkillScale(strong, weak), 0.0)
        // Tech слабого игрока: 600 из 1200 в одиночном показе (0,5) и 600 из 2400 в общем (0,25).
        val reach = (SkillTechVertex - SkillCentroid).getDistance()
        assertEquals(0.5f, (skillVertices(weak).tech - SkillCentroid).getDistance() / reach, EPS)
        assertEquals(0.25f, (skillVertices(weak, scale = 2.0).tech - SkillCentroid).getDistance() / reach, EPS)
    }

    @Test
    fun `a shared scale below one is ignored`() {
        assertOffset(skillVertices(typical).acc, skillVertices(typical, scale = 0.3).acc)
    }

    @Test
    fun `vertices are in the centre at progress 0 and on the player value at progress 1`() {
        val start = skillVertices(typical, progress = 0f)
        assertOffset(SkillCentroid, start.tech)
        assertOffset(SkillCentroid, start.acc)
        assertOffset(SkillCentroid, start.pass)

        val end = skillVertices(typical, progress = 1f)
        val tech = 901.18f / 1200f
        assertOffset(SkillCentroid + (SkillTechVertex - SkillCentroid) * tech, end.tech)
    }

    @Test
    fun `a full axis reaches the reference vertex`() {
        val full = skillVertices(SkillValues(acc = SkillAccMax, tech = SkillTechMax, pass = SkillPassMax))

        assertOffset(SkillTechVertex, full.tech)
        assertOffset(SkillAccVertex, full.acc)
        assertOffset(SkillPassVertex, full.pass)
    }

    @Test
    fun `the reference triangle is equilateral with the centroid inside`() {
        val side = (SkillAccVertex - SkillTechVertex).getDistance()
        assertEquals(side, (SkillPassVertex - SkillTechVertex).getDistance(), EPS)
        assertEquals(side, (SkillPassVertex - SkillAccVertex).getDistance(), EPS)
        val mean = (SkillTechVertex + SkillAccVertex + SkillPassVertex) / 3f
        assertOffset(mean, SkillCentroid)
    }

    @Test
    fun `a value exactly at the max does not stretch the scale`() {
        val atMax = SkillValues(acc = SkillAccMax, tech = SkillTechMax, pass = SkillPassMax)

        assertEquals(1.0, skillAxisScale(SkillTechMax, SkillTechMax), 0.0)
        assertEquals(1.0, atMax.scale, 0.0)
    }

    @Test
    fun `NaN and infinite values count as zero`() {
        val broken = SkillValues(acc = Double.NaN, tech = Double.POSITIVE_INFINITY, pass = Double.NEGATIVE_INFINITY)

        assertFalse(broken.hasSkills)
        assertEquals(1.0, broken.scale, 0.0)
        assertEquals(1.0, skillAxisScale(Double.POSITIVE_INFINITY, SkillTechMax), 0.0)
        assertEquals(0.0, normalizedSkill(Double.NaN, SkillAccMax, 1.0), 0.0)
        assertEquals(0.0, normalizedSkill(Double.POSITIVE_INFINITY, SkillAccMax, 1.0), 0.0)
        val vertices = skillVertices(broken)
        assertOffset(SkillCentroid, vertices.tech)
        assertOffset(SkillCentroid, vertices.acc)
        assertOffset(SkillCentroid, vertices.pass)
    }

    @Test
    fun `an infinite axis does not hide a finite one`() {
        val mixed = SkillValues(acc = Double.POSITIVE_INFINITY, tech = 600.0, pass = 0.0)

        assertTrue(mixed.hasSkills)
        assertEquals(1.0, mixed.scale, 0.0)
        assertEquals(0.5, normalizedSkill(mixed.tech, SkillTechMax, mixed.scale), 1e-9)
    }

    @Test
    fun `negative values count as zero`() {
        val negative = SkillValues(acc = -5.0, tech = -1.0, pass = -0.0)

        assertFalse(negative.hasSkills)
        assertEquals(1.0, negative.scale, 0.0)
        assertEquals(0.0, normalizedSkill(-10.0, SkillTechMax, 1.0), 0.0)
        assertOffset(SkillCentroid, skillVertices(negative).tech)
    }

    private companion object {
        const val EPS = 1e-5f
    }
}
