package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/**
 * Сверяет оценки раскладки (строка 1,36 размера шрифта, символ 0,55 em) с настоящим измерением текста в настоящем
 * виджете: PP, имя и ранг, которые раскладка оставила, в выводе Glance (`GlanceRemoteViews`, то же, что видит
 * превью и лаунчер) целиком внутри отступов и не обрезаны. Размер собирается заново для каждого случая: раскладку
 * Glance решает при сборке. В LEGACY Robolectric меряет текст фиктивно, поэтому NATIVE (см. `testing.md`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w480dp-h900dp")
class WidgetPreviewFitTest {
    private val baseContext: Context = ApplicationProvider.getApplicationContext()
    private val wide = WidgetState.Profile(
        name = "LongPlayerName",
        pp = "12,345.67",
        rank = "#123,456",
        ppChange = WidgetChange("+1,234.56", WidgetTrend.Up, "1,234.56"),
        rankChange = WidgetChange("+1,234", WidgetTrend.Up, "1,234"),
        country = "UA #12,210",
        skills = SkillValues(acc = 6100.0, tech = 820.0, pass = 2200.0),
        lastScore = null,
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )
    private val short = wide.copy(
        name = "Opponent",
        pp = "9,083.81",
        rank = "#8,725",
        ppChange = WidgetChange("+74.85", WidgetTrend.Up, "74.85"),
        lastScore = WidgetLastScore(1, "Song", null, "96.42%", "312.40"),
    )
    private val sizes = listOf(
        DpSize(58.dp, 78.dp),
        DpSize(98.dp, 93.dp),
        DpSize(110.dp, 60.dp),
        DpSize(150.dp, 78.dp),
        DpSize(180.dp, 90.dp),
        DpSize(243.dp, 78.dp),
        DpSize(270.dp, 180.dp),
        DpSize(360.dp, 90.dp),
        DpSize(360.dp, 270.dp),
    )

    /** Показывает [state] в [size] и возвращает раскладку; всё, что она оставила, проверяется измерением. */
    private fun check(
        size: DpSize,
        config: WidgetConfig,
        fontScale: Float,
        state: WidgetState.Profile = wide,
    ): WidgetLayout {
        val context = contextWithFontScale(baseContext, fontScale)
        val layout = widgetLayout(config, state, size, fontScale)
        val model = profileModel(context, state, config)
        val root = renderGlance(context, size) { WidgetContent(model) }
        val label = "$size ${config.textSize} x$fontScale ${state.name}"
        val pp = if (layout.showPpUnit) context.getString(R.string.widget_pp, state.pp) else layout.ppNumber(state.pp)
        val texts = buildList {
            if (layout.showName) add(state.name)
            add(pp)
            if (layout.showRank) add(state.rank)
            weeklyChangeParts(state, layout, fontScale).firstOrNull()?.let { add(changePartText(context, it)) }
            val score = state.lastScore
            if (layout.showLastScore && score != null) {
                val pp = score.pp?.takeIf { layout.lastScorePp }?.let { "$it pp" }
                add(listOfNotNull(score.accuracy, pp).joinToString(" · "))
            }
        }
        for (text in texts) assertTextFits(root, text, label, layout.padding.value)
        return layout
    }

    @Test
    fun `the pp, name and rank the layout keeps are measured inside the preview at medium text`() {
        sizes.forEach { check(it, WidgetConfig(), fontScale = 1f) }
    }

    @Test
    fun `they stay inside with large text`() {
        sizes.forEach { check(it, WidgetConfig(textSize = WidgetTextSize.Large), fontScale = 1f) }
    }

    @Test
    fun `they stay inside with a bigger system font`() {
        assertFontScaling(contextWithFontScale(baseContext, 1.3f), linear = false)
        sizes.forEach { check(it, WidgetConfig(), fontScale = 1.3f) }
    }

    // Android 13 и ниже масштабируют sp линейно, как и оценки раскладки; на SDK 35 крупный текст растёт меньше.
    @Test
    @Config(sdk = [33])
    fun `they stay inside with a bigger system font on linear font scaling`() {
        assertFontScaling(contextWithFontScale(baseContext, 1.3f), linear = true)
        sizes.forEach { check(it, WidgetConfig(), fontScale = 1.3f) }
    }

    @Test
    fun `short data stays inside at the sizes seen on a phone, with the last score`() {
        val config = WidgetConfig(showLastScore = true, showSkillTriangle = true)
        for (size in sizes + DpSize(150.dp, 171.dp) + DpSize(150.dp, 262.dp) + DpSize(243.dp, 171.dp)) {
            check(size, config, fontScale = 1f, state = short)
        }
    }

    // Тире шире цифры, а оценка ширины считает все символы одинаковыми.
    @Test
    fun `the dash of an unknown rank stays inside`() {
        val unranked = short.copy(pp = "0.00", rank = "#—", ppChange = null, rankChange = null)
        for (scale in listOf(1f, 1.3f)) {
            sizes.forEach { check(it, WidgetConfig(), scale, unranked) }
        }
    }

    @Test
    fun `a two by one puts the rank next to the name and still measures inside`() {
        val layout = check(DpSize(150.dp, 78.dp), WidgetConfig(), fontScale = 1f, state = short)

        assertTrue(layout.rankInHeader)
        assertTrue(layout.showRank)
    }

    @Test
    fun `a big widget scales the values up and they still fit`() {
        val layout = check(DpSize(360.dp, 270.dp), WidgetConfig(), fontScale = 1f, state = short)

        assertTrue(layout.ppSp > layout.textSizes.value)
    }

    @Test
    fun `a one by one shows the bare number without decimals when it would be too small`() {
        val layout = check(DpSize(58.dp, 78.dp), WidgetConfig(), fontScale = 1f, state = short)

        assertFalse(layout.showPpUnit)
        assertFalse(layout.ppDecimals)
        assertTrue(layout.ppSp >= 14f)
    }

    @Test
    fun `the last score line with accuracy only is measured whole`() {
        val layout = check(DpSize(150.dp, 171.dp), WidgetConfig(showLastScore = true), fontScale = 1f, state = short)

        assertTrue(layout.showLastScore)
    }

    @Test
    fun `the weekly line that no longer fits a two by one with font padding is hidden, not cut`() {
        val layout = check(DpSize(150.dp, 78.dp), WidgetConfig(), fontScale = 1f, state = short)

        assertFalse(layout.showWeeklyChange)
        assertTrue(WidgetOption.WeeklyChange in layout.hidden)
    }
}
