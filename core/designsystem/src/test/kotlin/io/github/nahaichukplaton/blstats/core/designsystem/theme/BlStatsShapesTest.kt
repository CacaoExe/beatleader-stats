package io.github.nahaichukplaton.blstats.core.designsystem.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BlStatsShapesTest {
    @Test
    fun `skewed shapes keep the current saber look`() {
        assertSame(SaberButtonShape, SkewedShapes.buttonShape)
        assertEquals(22.dp, SkewedShapes.buttonHorizontalPadding)
        // Поле сегмента переключателя от кнопки не зависит.
        assertEquals(14.dp, SkewedShapes.segmentHorizontalPadding)
        // Сегменты заходят друг на друга на ширину наклона, чтобы наклонный стык был сплошным.
        assertEquals((48 * 0.28f).dp, SkewedShapes.segmentOverlap)
        assertEquals(SkewedShapes.segmentShape(1, 3), SkewedShapes.segmentShape(1, 3))
        assertNotEquals(SkewedShapes.segmentShape(0, 3), SkewedShapes.segmentShape(1, 3))
        assertEquals(RoundedCornerShape(6.dp), SkewedShapes.tileShape)
    }

    @Test
    fun `rounded shapes keep the current dusk look`() {
        assertEquals(RoundedCornerShape(10.dp), RoundedShapes.buttonShape)
        assertEquals(20.dp, RoundedShapes.buttonHorizontalPadding)
        assertEquals(10.dp, RoundedShapes.segmentHorizontalPadding)
        assertEquals(0.dp, RoundedShapes.segmentOverlap)
        assertEquals(
            RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 0.dp, bottomEnd = 0.dp),
            RoundedShapes.segmentShape(0, 3),
        )
        assertEquals(RoundedCornerShape(0.dp), RoundedShapes.segmentShape(1, 3))
        assertEquals(RoundedCornerShape(20.dp), RoundedShapes.tileShape)
    }

    @Test
    fun `pill segments round only the outer ends`() {
        assertEquals(12.dp, PillShapes.buttonHorizontalPadding)
        assertEquals(12.dp, PillShapes.segmentHorizontalPadding)
        assertEquals(
            RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50, topEndPercent = 0, bottomEndPercent = 0),
            PillShapes.segmentShape(0, 3),
        )
        assertEquals(
            RoundedCornerShape(topStartPercent = 0, bottomStartPercent = 0, topEndPercent = 50, bottomEndPercent = 50),
            PillShapes.segmentShape(2, 3),
        )
        assertEquals(
            RoundedCornerShape(topStartPercent = 0, bottomStartPercent = 0, topEndPercent = 0, bottomEndPercent = 0),
            PillShapes.segmentShape(1, 3),
        )
    }

    @Test
    fun `chamfer segments cut only the outer corners`() {
        assertEquals(
            CutCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 0.dp, bottomEnd = 0.dp),
            ChamferShapes.segmentShape(0, 3),
        )
        assertEquals(
            CutCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 10.dp, bottomEnd = 10.dp),
            ChamferShapes.segmentShape(2, 3),
        )
        assertEquals(CutCornerShape(0.dp), ChamferShapes.segmentShape(1, 3))
    }

    @Test
    fun `skewed card shape keeps the original 12 dp corners`() {
        assertEquals(RoundedCornerShape(12.dp), SkewedShapes.cardShape)
    }

    @Test
    fun `rounded and pill card shapes grow with the button shape`() {
        assertEquals(RoundedCornerShape(16.dp), RoundedShapes.cardShape)
        val size = Size(300f, 64f)
        val rounded = cornerRadius(RoundedShapes.cardShape, size)
        val pill = cornerRadius(PillShapes.cardShape, size)
        assertTrue(pill > rounded, "pill $pill must exceed rounded $rounded")
    }

    @Test
    fun `pill card shape is a full capsule on a short card`() {
        assertEquals(32f, cornerRadius(PillShapes.cardShape, Size(300f, 64f)))
    }

    @Test
    fun `pill card shape caps the radius on a tall card`() {
        assertEquals(48f, cornerRadius(PillShapes.cardShape, Size(300f, 160f)))
    }

    @Test
    fun `only the pill style insets card content`() {
        assertEquals(16.dp, PillShapes.cardContentInset)
        assertEquals(0.dp, SkewedShapes.cardContentInset)
        assertEquals(0.dp, RoundedShapes.cardContentInset)
        assertEquals(0.dp, ChamferShapes.cardContentInset)
    }

    private fun cornerRadius(shape: Shape, size: Size): Float {
        // Плотность 1, поэтому пиксели равны dp.
        val outline = shape.createOutline(size, LayoutDirection.Ltr, Density(1f)) as Outline.Rounded
        return outline.roundRect.topLeftCornerRadius.x
    }

    @Test
    fun `chamfer card shape is a cut corner shape`() {
        assertEquals(CutCornerShape(12.dp), ChamferShapes.cardShape)
    }

    @Test
    fun `a single segment shapes all four corners`() {
        assertEquals(RoundedCornerShape(percent = 50), PillShapes.segmentShape(0, 1))
        assertEquals(CutCornerShape(10.dp), ChamferShapes.segmentShape(0, 1))
    }
}
