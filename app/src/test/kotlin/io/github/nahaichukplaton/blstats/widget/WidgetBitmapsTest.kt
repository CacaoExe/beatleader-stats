package io.github.nahaichukplaton.blstats.widget

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.max
import android.graphics.Color as AndroidColor

private const val HALF_ALPHA = 128

// Пиксели проверяем только в NATIVE: в LEGACY Canvas Robolectric ничего не рисует.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class WidgetBitmapsTest {
    private fun solid(width: Int, height: Int, color: Int) =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { it.eraseColor(color) }

    private fun alpha(bitmap: Bitmap, x: Int, y: Int) = AndroidColor.alpha(bitmap.getPixel(x, y))

    @Test
    fun `the gradient runs from the start to the end colour with the opacity applied`() {
        val bitmap = gradientBitmap(Color.Red, Color.Blue, alpha = 0.5f, width = 50, height = 30)

        assertEquals(50, bitmap.width)
        assertEquals(30, bitmap.height)
        val topLeft = bitmap.getPixel(0, 0)
        val bottomRight = bitmap.getPixel(49, 29)
        assertTrue(AndroidColor.red(topLeft) > 200 && AndroidColor.blue(topLeft) < 40)
        assertTrue(AndroidColor.blue(bottomRight) > 200 && AndroidColor.red(bottomRight) < 40)
        assertTrue(abs(AndroidColor.alpha(topLeft) - 128) <= 2)
        assertTrue(abs(AndroidColor.alpha(bottomRight) - 128) <= 2)
    }

    @Test
    fun `a rounded backdrop has transparent corners and an opaque middle`() {
        val bitmap = gradientBitmap(Color.Red, Color.Blue, alpha = 1f, cornerPx = 10f, width = 50, height = 30)

        assertEquals(0, alpha(bitmap, 0, 0))
        assertEquals(0, alpha(bitmap, 49, 29))
        assertEquals(255, alpha(bitmap, 25, 15))
        assertEquals(255, alpha(bitmap, 25, 0))
    }

    @Test
    fun `a square backdrop keeps its corners`() {
        val bitmap = gradientBitmap(Color.Red, Color.Blue, alpha = 1f, width = 50, height = 30)

        assertEquals(255, alpha(bitmap, 0, 0))
    }

    @Test
    fun `a baked solid backdrop follows the widget proportions and has round corners`() {
        val color = Color(0xFF202830)
        listOf(COMPACT_SIZE, MEDIUM_SIZE, LARGE_SIZE).forEach { size ->
            val bitmap = checkNotNull(backdropBitmap(WidgetBackdrop.Solid(color), 20, size, bakeCorners = true))

            assertEquals(BACKDROP_MAX_SIDE_PX, max(bitmap.width, bitmap.height))
            assertEquals(size.width.value / size.height.value, bitmap.width.toFloat() / bitmap.height, 0.03f)
            assertEquals(0, alpha(bitmap, 0, 0))
            assertEquals(0, alpha(bitmap, bitmap.width - 1, bitmap.height - 1))
            assertEquals(255, alpha(bitmap, bitmap.width / 2, bitmap.height / 2))
            assertEquals(color.toArgb(), bitmap.getPixel(bitmap.width / 2, bitmap.height / 2))
            // The corner is a circle, not an ellipse: the transparent run is as long along the top as down the side.
            val along = (0 until bitmap.width).first { alpha(bitmap, it, 0) > HALF_ALPHA }
            val down = (0 until bitmap.height).first { alpha(bitmap, 0, it) > HALF_ALPHA }
            assertTrue("$size: $along px along the top, $down px down the side", abs(along - down) <= 2)
            assertTrue(along > 0)
        }
    }

    @Test
    fun `a baked gradient backdrop is rounded too`() {
        val backdrop = WidgetBackdrop.Gradient(Color.Red, Color.Blue, alpha = 0.9f)

        val bitmap = checkNotNull(backdropBitmap(backdrop, 28, MEDIUM_SIZE, bakeCorners = true))

        assertEquals(0, alpha(bitmap, 0, 0))
        assertTrue(alpha(bitmap, bitmap.width / 2, bitmap.height / 2) > HALF_ALPHA)
    }

    @Test
    fun `without baking only the gradient is a small square cornered bitmap and a solid fill stays a colour`() {
        val gradient = checkNotNull(
            backdropBitmap(WidgetBackdrop.Gradient(Color.Red, Color.Blue, 1f), 20, LARGE_SIZE, bakeCorners = false),
        )

        assertEquals(GRADIENT_WIDTH_PX, gradient.width)
        assertEquals(255, alpha(gradient, 0, 0))
        assertNull(backdropBitmap(WidgetBackdrop.Solid(Color.Black), 20, LARGE_SIZE, bakeCorners = false))
        assertNull(backdropBitmap(WidgetBackdrop.None, 20, LARGE_SIZE, bakeCorners = true))
    }

    @Test
    fun `corners are baked only below android 12`() {
        assertTrue(cornersNeedBaking(sdk = 30))
        assertFalse(cornersNeedBaking(sdk = 31))
    }

    @Test
    fun `the default gradient is small enough for remote views`() {
        val bitmap = gradientBitmap(Color.Red, Color.Blue, alpha = 1f)

        assertTrue(bitmap.byteCount < 32 * 1024)
    }

    @Test
    fun `an avatar is cropped to a circle of the requested size`() {
        val bitmap = circleBitmap(solid(300, 200, AndroidColor.GREEN), sizePx = 40)

        assertEquals(40, bitmap.width)
        assertEquals(40, bitmap.height)
        assertEquals(0, alpha(bitmap, 0, 0))
        assertEquals(0, alpha(bitmap, 39, 39))
        assertEquals(255, alpha(bitmap, 20, 20))
        assertEquals(AndroidColor.GREEN, bitmap.getPixel(20, 20))
    }

    @Test
    fun `a cover keeps its edges and rounds the corners`() {
        val bitmap = roundedBitmap(solid(200, 300, AndroidColor.BLUE), sizePx = 50)

        assertEquals(0, alpha(bitmap, 0, 0))
        assertEquals(255, alpha(bitmap, 25, 0))
        assertEquals(255, alpha(bitmap, 25, 25))
    }

    @Test
    fun `placeholders are translucent shapes`() {
        val circle = placeholderBitmap(30, Color.Gray, circle = true)
        val square = placeholderBitmap(30, Color.Gray, circle = false)

        assertEquals(0, alpha(circle, 0, 0))
        assertTrue(alpha(circle, 15, 15) in 1..254)
        assertTrue(alpha(square, 15, 15) in 1..254)
    }

    @Test
    fun `a skill vertex moves from the centre towards its corner with the value`() {
        val (reference, none) = skillPolygons(SkillValues(acc = 0.0, tech = 0.0, pass = 0.0))
        val (_, half) = skillPolygons(SkillValues(acc = 7250.0, tech = 600.0, pass = 1500.0))
        val (_, full) = skillPolygons(SkillValues(acc = 14500.0, tech = 1200.0, pass = 3000.0))

        // All zero: every vertex sits in the centre.
        assertEquals(none.tech, none.acc)
        assertEquals(none.acc, none.pass)
        // The maximum reaches the reference corner, half the maximum is halfway.
        assertEquals(reference.tech.x, full.tech.x, 0.001f)
        assertEquals(reference.acc.x, full.acc.x, 0.001f)
        assertEquals(reference.pass.y, full.pass.y, 0.001f)
        assertEquals((none.acc.x + reference.acc.x) / 2, half.acc.x, 0.001f)
        // Tech is top left, acc top right, pass at the bottom.
        assertTrue(reference.tech.x < reference.acc.x)
        assertTrue(reference.pass.y > reference.tech.y)
    }

    @Test
    fun `a value above the reference maximum stretches the whole triangle scale`() {
        val (reference, polygon) = skillPolygons(SkillValues(acc = 29000.0, tech = 1200.0, pass = 3000.0))

        // Acc is twice its maximum: it reaches the corner, the others only half way.
        assertEquals(reference.acc.x, polygon.acc.x, 0.001f)
        assertTrue(polygon.tech.x > reference.tech.x)
    }

    @Test
    fun `the triangle bitmap fills the player's area and leaves the outside clear`() {
        val skills = SkillValues(acc = 7000.0, tech = 900.0, pass = 1500.0)

        val bitmap = skillTriangleBitmap(skills, TRIANGLE_PX, Color.Red, Color.Blue, Color.Gray)

        assertEquals(TRIANGLE_PX, bitmap.width)
        assertEquals(TRIANGLE_PX, bitmap.height)
        // The centroid is inside every skill triangle, the corner of the square is outside.
        val centre = TRIANGLE_PX / 2
        assertTrue(alpha(bitmap, centre, (TRIANGLE_PX * 0.42f).toInt()) > 0)
        assertEquals(0, alpha(bitmap, 0, 0))
        assertEquals(0, alpha(bitmap, TRIANGLE_PX - 1, TRIANGLE_PX - 1))
    }

    @Test
    fun `all widget bitmaps together stay small`() {
        val total = AVATAR_PX * AVATAR_PX * 4 + COVER_PX * COVER_PX * 4 + TRIANGLE_PX * TRIANGLE_PX * 4 +
            GRADIENT_WIDTH_PX * GRADIENT_HEIGHT_PX * 4

        assertTrue(total < 200 * 1024)
    }
}
