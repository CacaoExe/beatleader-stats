package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TagFontSizesTest {
    private val radii = listOf(1f, 6f, 9f, 15f, 47f)

    @Test
    fun `large font does not take away the smallest tag`() {
        radii.forEach { radius ->
            assertTrue(
                tagFontSizes(radius, fontScale = 2f).last() <= tagFontSizes(radius, fontScale = 1f).last(),
                "radius $radius: ${tagFontSizes(radius, fontScale = 2f)}",
            )
        }
    }

    @Test
    fun `sizes go strictly down for any font`() {
        listOf(0.85f, 1f, 1.15f, 1.3f, 2f).forEach { fontScale ->
            radii.forEach { radius ->
                val sizes = tagFontSizes(radius, fontScale)
                assertEquals(sizes.distinct().sortedDescending(), sizes, "radius $radius, font $fontScale")
            }
        }
    }

    @Test
    fun `larger font makes the full tag larger`() {
        val usual = tagFontSizes(radius = 15f, fontScale = 1f).first()

        assertTrue(tagFontSizes(radius = 15f, fontScale = 2f).first() > usual)
    }
}
