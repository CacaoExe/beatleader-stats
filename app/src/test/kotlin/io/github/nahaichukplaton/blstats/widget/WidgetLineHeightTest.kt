package io.github.nahaichukplaton.blstats.widget

import android.util.TypedValue
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Glance рисует текст через `TextView` с отступами шрифта (`includeFontPadding = true`), и строка там выше, чем в
 * Compose без них. Оценка `LINE_HEIGHT` должна быть не меньше настоящей высоты строки `TextView`. В LEGACY
 * Robolectric меряет текст фиктивно, поэтому NATIVE.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "xxxhdpi")
class WidgetLineHeightTest {
    private fun measuredFactor(sp: Float, bold: Boolean): Float {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val view = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            includeFontPadding = true
            setSingleLine()
            text = "Opponent 9,083.81 pp"
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        }
        val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, context.resources.displayMetrics)
        println("LINEFACTOR sp=$sp bold=$bold height=${view.measuredHeight} factor=${view.measuredHeight / px}")
        return view.measuredHeight / px
    }

    @Test
    fun `the line height estimate covers a text view with font padding`() {
        val factors = listOf(8f, 12f, 14f, 20f, 28f, 32f).flatMap { sp ->
            listOf(false, true).map { bold -> Triple(sp, bold, measuredFactor(sp, bold)) }
        }
        for ((sp, bold, factor) in factors) {
            assertTrue("$sp sp bold=$bold: $factor", factor <= LINE_HEIGHT + 0.001f)
        }
    }
}
