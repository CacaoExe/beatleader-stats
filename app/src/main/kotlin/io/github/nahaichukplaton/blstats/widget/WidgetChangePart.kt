package io.github.nahaichukplaton.blstats.widget

/**
 * Часть строки недельных изменений: «+24.32 pp ▲12 this week». Строку собирают из частей, а не из одного текста,
 * потому что у каждой свой цвет (рост, падение, подпись).
 */
sealed interface WidgetChangePart {
    /** Изменение PP: [change] со знаком, без «pp». */
    data class Pp(val change: WidgetChange) : WidgetChangePart

    /** Изменение ранга: [amount] без знака (его показывает стрелка по [trend]). */
    data class Rank(val amount: String, val trend: WidgetTrend) : WidgetChangePart

    /** Подпись «this week»: одна на всю строку, всегда последняя. */
    data object ThisWeek : WidgetChangePart
}

// Оценка ширины строки, чтобы не рвать значение, когда оно не помещается. Считаем в «символах»: узкие (пробел, точка,
// запятая) за половину, стрелка ранга за два (глиф берётся из запасного шрифта и шире цифры). Длины повторяют строки
// `widget_pp` (« pp»), `widget_rank_*` («▲») и `widget_this_week`.
internal const val PP_SUFFIX_CHARS = 2.5f
private const val RANK_ARROW_CHARS = 2f
private const val LABEL_CHARS = 8.5f
private const val NARROW_CHAR = 0.5f

// Средняя ширина символа в долях размера шрифта; запас на более широкие шрифты производителей (MiSans шире Roboto).
internal const val CHAR_EM = 0.55f

/**
 * Что показать в одной строке недельных изменений (PP, ранг и одна подпись «this week») и в каком порядке.
 * Пусто, если строку скрыла раскладка или данных нет. Если строка целиком не помещается в доступную ширину
 * ([WidgetLayout.weeklyWidthDp]: у обычного вида вся ширина, у полосы остаток после значений), отбрасывается сначала
 * ранг, потом подпись; число не обрезается и подпись не остаётся без числа.
 *
 * @param fontScale масштаб шрифта системы: текст виджета в sp растёт вместе с ним.
 */
fun weeklyChangeParts(profile: WidgetState.Profile, layout: WidgetLayout, fontScale: Float): List<WidgetChangePart> {
    if (!layout.showWeeklyChange) return emptyList()
    val candidates = weeklyCandidates(profile)
    val captionSp = layout.textSizes.caption * fontScale
    val fitting = candidates.firstOrNull { widthDp(it, captionSp) <= layout.weeklyWidthDp }
    return fitting ?: candidates.lastOrNull().orEmpty()
}

/** Варианты строки от полного до самого узкого (только число PP или ранга); пусто, если изменений нет. */
internal fun weeklyCandidates(profile: WidgetState.Profile): List<List<WidgetChangePart>> {
    val values = listOfNotNull(
        profile.ppChange?.let { WidgetChangePart.Pp(it) },
        profile.rankChange?.let { WidgetChangePart.Rank(it.amount, it.trend) },
    )
    if (values.isEmpty()) return emptyList()
    return buildList {
        add(values + WidgetChangePart.ThisWeek)
        if (values.size > 1) add(values.take(1) + WidgetChangePart.ThisWeek)
        add(values.take(1))
    }
}

internal fun chars(text: String): Float = text.sumOf { (if (it in " .,") NARROW_CHAR else 1f).toDouble() }.toFloat()

internal fun widthDp(parts: List<WidgetChangePart>, captionSp: Float): Float {
    val chars = parts.sumOf {
        when (it) {
            is WidgetChangePart.Pp -> chars(it.change.text) + PP_SUFFIX_CHARS
            is WidgetChangePart.Rank -> RANK_ARROW_CHARS + chars(it.amount)
            WidgetChangePart.ThisWeek -> LABEL_CHARS
        }.toDouble()
    }.toFloat()
    return chars * captionSp * CHAR_EM + (parts.size - 1) * SMALL_GAP.value
}
