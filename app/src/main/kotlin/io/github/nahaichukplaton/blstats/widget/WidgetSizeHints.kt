package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import java.time.Instant

/** Что случилось с PP и рангом, кроме скрытых строк. */
enum class WidgetArrangementNotice {
    /** Выбраны столбиком, но показаны рядом. */
    SideBySide,

    /** Выбраны рядом, но показаны столбиком. */
    Stacked,

    /** Ранг не поместился ни рядом с PP, ни под ним. */
    RankHidden,

    /** Ранг не поместился рядом с PP и под ним, поэтому стоит в шапке после имени. */
    RankInHeader,
}

/**
 * Что размер виджета не пускает.
 *
 * @property hiddenRows включённые строки, которые не помещаются, в порядке переключателей на экране.
 * @property fits выключенные параметры, которые при включении поместились бы (и не вытеснили бы другие строки).
 */
data class WidgetSizeHints(
    val hiddenRows: List<WidgetOption>,
    val arrangement: WidgetArrangementNotice?,
    val fits: Set<WidgetOption> = emptySet(),
) {
    val isEmpty: Boolean get() = hiddenRows.isEmpty() && arrangement == null
}

private val SAMPLE_PROFILE = WidgetState.Profile(
    name = "Player",
    pp = "9,999.99",
    rank = "#9,999",
    ppChange = WidgetChange("+99.99", WidgetTrend.Up, "99.99"),
    rankChange = WidgetChange("+99", WidgetTrend.Up, "99"),
    country = "XX #99",
    skills = SkillValues(acc = 6000.0, tech = 800.0, pass = 2000.0),
    lastScore = WidgetLastScore(1, "Song", null, "96.00%", "300.00"),
    updatedAt = Instant.EPOCH,
)

/**
 * Предупреждения для экрана настройки. Считаются по профилю, у которого недостающие данные (страна, треугольник,
 * последний скор, изменения, время) заполнены образцом: `hidden` самой раскладки молчит о строках без данных, а
 * экрану нужно знать, что размер не вместит строку, даже если у этого игрока её пока нет. Нет профиля (загрузка,
 * не выбран) — берётся образец целиком.
 */
fun widgetSizeHints(config: WidgetConfig, state: WidgetState, size: DpSize, fontScale: Float): WidgetSizeHints {
    val real = state as? WidgetState.Profile
    val profile = if (real == null) {
        SAMPLE_PROFILE
    } else {
        real.copy(
            ppChange = real.ppChange ?: SAMPLE_PROFILE.ppChange,
            country = real.country ?: SAMPLE_PROFILE.country,
            skills = real.skills ?: SAMPLE_PROFILE.skills,
            lastScore = real.lastScore ?: SAMPLE_PROFILE.lastScore,
            updatedAt = real.updatedAt ?: SAMPLE_PROFILE.updatedAt,
        )
    }
    val layout = widgetLayout(config, profile, size, fontScale)
    val notice = when {
        !layout.showRank -> WidgetArrangementNotice.RankHidden
        layout.rankInHeader -> WidgetArrangementNotice.RankInHeader
        WidgetOption.Stacked !in layout.hidden -> null
        config.arrangement == WidgetArrangement.Stacked -> WidgetArrangementNotice.SideBySide
        else -> WidgetArrangementNotice.Stacked
    }
    val hidden = WidgetOption.entries.filter { it != WidgetOption.Stacked && it in layout.hidden }
    // Параметр, который выключен, но поместился бы: показан сам и ничего из уже показанного не ухудшает (ни одна
    // строка не пропадает, ранг, расположение и строка скора остаются теми же). Размер крупных PP и имени при этом
    // может уменьшиться: это допустимая цена, они растут только от лишнего места.
    val fits = fittingOptions(
        options = WidgetOption.entries,
        config = config,
        current = layout,
        enable = { c, option -> c.with(option) },
        layoutOf = { widgetLayout(it, profile, size, fontScale) },
        isHidden = { after, option -> option in after.hidden },
        degrades = { after, before -> after.degrades(before) },
    )
    return WidgetSizeHints(hidden, notice, fits)
}

/** Что включить в настройке: параметр, у которого переключатель сейчас выключен. */
private fun WidgetConfig.with(option: WidgetOption): WidgetConfig? = when (option) {
    WidgetOption.Avatar -> copy(showAvatar = true).takeIf { !showAvatar }
    WidgetOption.Name -> copy(showName = true).takeIf { !showName }
    WidgetOption.Country -> copy(showCountry = true).takeIf { !showCountry }
    WidgetOption.WeeklyChange -> copy(showWeeklyChange = true).takeIf { !showWeeklyChange }
    WidgetOption.SkillTriangle -> copy(showSkillTriangle = true).takeIf { !showSkillTriangle }
    WidgetOption.LastScore -> copy(showLastScore = true).takeIf { !showLastScore }
    WidgetOption.UpdatedAt -> copy(showUpdatedAt = true).takeIf { !showUpdatedAt }
    WidgetOption.Stacked -> null
}

/** Эта раскладка хуже [before]: пропала показанная строка или изменился ранг, расположение, строка скора. */
private fun WidgetLayout.degrades(before: WidgetLayout): Boolean {
    val rows = listOf(
        before.showAvatar to showAvatar,
        before.showName to showName,
        before.showCountry to showCountry,
        before.showWeeklyChange to showWeeklyChange,
        before.showSkillTriangle to showSkillTriangle,
        before.showLastScore to showLastScore,
        before.showUpdatedAt to showUpdatedAt,
    )
    val lostRow = rows.any { (was, now) -> was && !now }
    val rankChanged = showRank != before.showRank || rankInHeader != before.rankInHeader || stacked != before.stacked
    val scoreCut = before.showLastScore && lastScorePp != before.lastScorePp
    return lostRow || rankChanged || scoreCut
}

/** Только то, от чего зависит [widgetLayout]: ключ для `remember`, чтобы цвета и непрозрачность его не сбрасывали. */
internal fun WidgetConfig.layoutOnly(): WidgetConfig = WidgetConfig(
    textSize = textSize,
    arrangement = arrangement,
    showAvatar = showAvatar,
    showName = showName,
    showCountry = showCountry,
    showWeeklyChange = showWeeklyChange,
    showSkillTriangle = showSkillTriangle,
    showLastScore = showLastScore,
    showUpdatedAt = showUpdatedAt,
)
