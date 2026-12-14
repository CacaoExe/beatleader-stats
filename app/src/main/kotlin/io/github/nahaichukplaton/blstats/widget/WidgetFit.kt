package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize

/** Какие строки и как показаны; заполняется [Fitter]. */
internal class FitPlan {
    var avatar = false
    var name = false
    var country = false
    var weekly = false
    var triangle = false
    var lastScore = false
    var updated = false
    var rank = false
    var stacked = false

    /** Ранг стоит в шапке после имени, а не в строке значений. */
    var rankInHeader = false

    /** Строка последнего скора с PP; без него только точность. */
    var lastScorePp = true

    /** У PP есть « pp» (у самого маленького вида числу отдаётся всё место). */
    var ppUnit = true

    /** У PP есть дробная часть (у самого маленького вида её убирают, если иначе число слишком мелкое). */
    var ppDecimals = true
}

internal class FitResult(
    val plan: FitPlan,
    val ppSp: Float,
    val nameSp: Float,
    val contentHeightDp: Float,
    val weeklyWidthDp: Float,
)

// Высота строки в долях размера шрифта у `TextView` с отступами шрифта (Glance): `WidgetLineHeightTest` меряет
// 1,336-1,357 (Roboto, 8-32 sp), берём 1,36. Превью включает те же отступы, иначе Compose даёт около 1,2.
internal const val LINE_HEIGHT = 1.36f

// Длина подписи «Updated 59 min ago» в символах (узкие считаются за половину).
internal const val UPDATED_CHARS = 17f

// Разделитель « · » в строке «точность · PP» в символах.
internal const val STATS_SEPARATOR_CHARS = 2f

// Жирный текст PP, ранга и имени шире обычного: `WidgetPreviewFitTest` меряет 0,58-0,61 em на символ, берём 0,62.
internal const val BOLD_CHAR_EM = 0.62f

// Запас, чтобы подогнанный PP не упирался в край из-за округления; меньше этого размера PP не сжимается.
internal const val FIT_MARGIN = 0.995f
internal const val MIN_PP_SP = 8f

// Мельче этого число в `Tiny` нечитаемо: тогда дробная часть убирается.
internal const val READABLE_TINY_SP = 14f

// Во сколько раз самый маленький вид может увеличить число относительно размера из настройки.
internal const val MAX_UPSCALE = 1.6f

// Шаги увеличения значений и имени, когда вокруг остаётся много места (от большего к меньшему).
private val UPSCALE_STEPS = listOf(1.6f, 1.5f, 1.4f, 1.3f, 1.2f, 1.1f)

// Шаги, на которые полоса сжимает PP и ранг, чтобы ранг (приоритетнее аватара) всё же поместился.
internal val STRIP_SCALES = listOf(1f, 0.9f, 0.8f, 0.7f, 0.6f)

/**
 * Прикидывает по размерам в dp, какие из включённых строк помещаются. Оценка грубая (высота строки — размер шрифта
 * на [LINE_HEIGHT], ширина — символы на 0,55 em), но с запасом в сторону «скрыть»: строка либо показана целиком,
 * либо нет. PP и ранг не скрываются, а сжимаются ([ppSp]), пока PP не влезет в ширину и высоту; когда места много,
 * они (и имя) наоборот растут до [MAX_UPSCALE].
 */
@Suppress("TooManyFunctions")
internal class Fitter(
    private val config: WidgetConfig,
    private val profile: WidgetState.Profile?,
    size: DpSize,
    private val fontScale: Float,
    private val text: WidgetTextSizes,
) {
    // У `Tiny` поля уже: на 1x1 лаунчера (около 58x78 dp) с 12 dp число было бы мелким.
    private val padding = if (widgetShape(size) == WidgetShape.Tiny) TINY_PADDING.value else WIDGET_PADDING.value
    private val width = size.width.value - 2 * padding
    private val budget = size.height.value - 2 * padding

    private val wantsWeekly = config.showWeeklyChange && profile?.let { weeklyCandidates(it).isNotEmpty() } == true
    private val wantsCountry = config.showCountry && profile?.country != null
    private val wantsUpdated = config.showUpdatedAt && profile?.updatedAt != null
    private val wantsTriangle = config.showSkillTriangle && profile?.skills != null
    private val wantsLastScore = config.showLastScore && profile?.lastScore != null

    /** Размер PP и ранга: обычный, а если PP шире ширины или выше высоты, сжатый до того, что помещается. */
    private val ppSp: Float = run {
        val wide = ppWidth(text.value)
        val byWidth = if (wide <= width) text.value else text.value * width / wide * FIT_MARGIN
        val byHeight = budget / (fontScale * LINE_HEIGHT)
        minOf(text.value, byWidth, byHeight).coerceAtLeast(MIN_PP_SP)
    }

    private val narrowestWeekly: Float? =
        profile?.let { weeklyCandidates(it).lastOrNull() }?.let { widthDp(it, text.caption * fontScale) }

    fun fit(shape: WidgetShape): FitResult = when (shape) {
        WidgetShape.Tiny -> tiny()
        WidgetShape.Strip -> strip()
        WidgetShape.Regular -> regular()
    }

    private fun line(sp: Float) = sp * fontScale * LINE_HEIGHT

    private fun textWidth(chars: Float, sp: Float, em: Float = CHAR_EM) = chars * sp * fontScale * em

    private fun ppWidth(sp: Float, unit: Boolean = true, decimals: Boolean = true): Float {
        val pp = profile?.pp.orEmpty().let { if (decimals) it else ppWithoutDecimals(it) }
        return textWidth(chars(pp) + if (unit) PP_SUFFIX_CHARS else 0f, sp, BOLD_CHAR_EM)
    }

    private fun rankWidth(sp: Float) = textWidth(chars(profile?.rank.orEmpty()), sp, BOLD_CHAR_EM)

    private fun nameWidth(sp: Float = text.body) = textWidth(chars(profile?.name.orEmpty()), sp, BOLD_CHAR_EM)

    /**
     * Самый маленький вид: только число без « pp», самое крупное из тех, что влезают в ширину и высоту. Не читается
     * (меньше [READABLE_TINY_SP]) — дробная часть убирается, если с целым числом крупнее.
     */
    private fun tiny(): FitResult {
        val withDecimals = tinySp(decimals = true)
        val decimals = withDecimals >= READABLE_TINY_SP || tinySp(decimals = false) <= withDecimals
        val sp = if (decimals) withDecimals else tinySp(decimals = false)
        val plan = FitPlan().apply {
            ppUnit = false
            ppDecimals = decimals
        }
        return FitResult(plan, sp, text.body, line(sp), width)
    }

    private fun tinySp(decimals: Boolean): Float {
        val wide = ppWidth(text.value, unit = false, decimals = decimals)
        val byWidth = if (wide <= 0f) Float.MAX_VALUE else text.value * width / wide * FIT_MARGIN
        val byHeight = budget / (fontScale * LINE_HEIGHT)
        return minOf(text.value * MAX_UPSCALE, byWidth, byHeight).coerceAtLeast(MIN_PP_SP)
    }

    /**
     * Полоса: по приоритету PP, имя, ранг, аватар, недельное изменение; пока очередная часть не вошла по ширине,
     * ниже по приоритету ничего не берётся. Чтобы вошёл ранг, PP и ранг сжимаются (до [STRIP_SCALES]).
     */
    private fun strip(): FitResult {
        val scales = STRIP_SCALES.map { (ppSp * it).coerceAtLeast(MIN_PP_SP) }.distinct()
        val (sp, plan, used) = scales.map { stripAt(it) }.firstOrNull { it.second.rank || profile == null }
            ?: stripAt(ppSp)
        val room = width - used - SMALL_GAP.value
        val narrowest = narrowestWeekly
        val avatarKept = plan.avatar == (config.showAvatar && AVATAR_SIZE.value <= budget)
        val weeklyFits = narrowest != null && narrowest <= room && line(text.caption) <= budget
        if (wantsWeekly && weeklyFits && avatarKept) {
            plan.weekly = true
        }
        val rowHeight = maxOf(
            line(sp),
            if (plan.avatar) AVATAR_SIZE.value else 0f,
            if (plan.name) line(text.body) else 0f,
            if (plan.weekly) line(text.caption) else 0f,
        )
        return FitResult(plan, sp, text.body, rowHeight, room)
    }

    /** Что из аватара, имени и ранга помещается в строку при размере значений [sp]; третье — занятая ширина. */
    private fun stripAt(sp: Float): Triple<Float, FitPlan, Float> {
        val plan = FitPlan()
        var used = ppWidth(sp)
        var open = true

        fun take(wanted: Boolean, cost: Float, set: FitPlan.() -> Unit) {
            if (!wanted || !open) return
            if (used + cost <= width) {
                plan.set()
                used += cost
            } else {
                open = false
            }
        }
        take(config.showName && line(text.body) <= budget, nameWidth() + SMALL_GAP.value) { name = true }
        take(profile != null, WIDGET_PADDING.value + rankWidth(sp)) { rank = true }
        take(config.showAvatar && AVATAR_SIZE.value <= budget, AVATAR_SIZE.value + SMALL_GAP.value) { avatar = true }
        return Triple(sp, plan, used)
    }

    private fun regular(): FitResult {
        val plan = FitPlan()
        var open = true

        // Высота, которой не хватило, закрывает всё ниже по приоритету; не хватившая ширина — только эту строку.
        fun add(wanted: Boolean, widthOk: () -> Boolean = { true }, set: FitPlan.(Boolean) -> Unit) {
            if (!wanted || !open) return
            plan.set(true)
            when {
                !widthOk() -> plan.set(false)
                height(plan) > budget -> {
                    plan.set(false)
                    open = false
                }
            }
        }

        add(config.showName, { headerWidth(plan) <= width }) { name = it }
        // Ранг идёт за именем: не поместилось имя по высоте — ранг не показывается, пока выше него пусто.
        if (open) placeRank(plan)
        add(config.showAvatar, { headerWidth(plan) <= width }) { avatar = it }
        add(wantsCountry, { headerWidth(plan) <= width }) { country = it }
        add(wantsWeekly, { narrowestWeekly?.let { it <= width } == true }) { weekly = it }
        add(wantsUpdated, { textWidth(UPDATED_CHARS, text.caption) + SMALL_GAP.value + REFRESH_SIZE.value <= width }) {
            updated = it
        }
        add(wantsTriangle) { triangle = it }
        add(wantsLastScore, { lastScorePp(plan) != null }) { lastScore = it }
        if (plan.lastScore) plan.lastScorePp = lastScorePp(plan) == true
        val (pp, name) = upscaled(plan)
        return FitResult(plan, pp, name, height(plan, pp, name), width)
    }

    /**
     * Ранг: в выбранном расположении; не помещается — в другом; нигде — в шапке после имени (если она с именем
     * вмещает его по ширине); иначе не показывается.
     */
    private fun placeRank(plan: FitPlan) {
        if (profile == null) return
        val preferred = config.arrangement == WidgetArrangement.Stacked
        val placed = listOf(preferred, !preferred).any { stacked ->
            plan.rank = true
            plan.stacked = stacked
            val widthOk = if (stacked) {
                maxOf(ppWidth(ppSp), rankWidth(ppSp)) <= width
            } else {
                ppWidth(ppSp) + WIDGET_PADDING.value + rankWidth(ppSp) <= width
            }
            widthOk && height(plan) <= budget
        }
        if (placed) return
        plan.stacked = false
        plan.rankInHeader = plan.name
        val fits = plan.name && headerWidth(plan) <= width
        plan.rankInHeader = fits
        plan.rank = fits
    }

    /** Значения и имя крупнее, пока всё выбранное помещается по высоте и ширине; сжатые не растут. */
    private fun upscaled(plan: FitPlan): Pair<Float, Float> {
        val k = UPSCALE_STEPS.firstOrNull { ppSp >= text.value && fitsScaled(plan, text.value * it, text.body * it) }
        return if (k == null) ppSp to text.body else text.value * k to text.body * k
    }

    private fun fitsScaled(plan: FitPlan, pp: Float, name: Float): Boolean {
        val valuesFit = when {
            ppWidth(pp) > width -> false
            !plan.rank || plan.rankInHeader -> true
            plan.stacked -> rankWidth(pp) <= width
            else -> ppWidth(pp) + WIDGET_PADDING.value + rankWidth(pp) <= width
        }
        return valuesFit && headerWidth(plan, name) <= width && height(plan, pp, name) <= budget
    }

    /** Ширина шапки: аватар, имя, ранг и страна в одной строке, из тех, что уже выбраны. */
    private fun headerWidth(plan: FitPlan, nameSp: Float = text.body): Float {
        val parts = buildList {
            if (plan.avatar) add(AVATAR_SIZE.value)
            if (plan.name) add(nameWidth(nameSp))
            if (plan.rankInHeader) add(rankWidth(nameSp))
            if (plan.country) add(textWidth(chars(profile?.country.orEmpty()), text.caption))
        }
        return parts.sum() + (parts.size - 1).coerceAtLeast(0) * SMALL_GAP.value
    }

    /**
     * Что из строки «точность · PP» последнего скора помещается рядом с обложкой: `true` — обе, `false` — только
     * точность, `null` — даже точность не влезает (строка скрывается целиком). Название может обрезаться.
     */
    private fun lastScorePp(plan: FitPlan): Boolean? {
        val score = profile?.lastScore ?: return null
        val triangle = if (plan.triangle) TRIANGLE_SIZE.value + WIDGET_PADDING.value else 0f
        val room = width - triangle - COVER_SIZE.value - SMALL_GAP.value
        val accuracy = textWidth(chars(score.accuracy), text.caption)
        val separator = STATS_SEPARATOR_CHARS + chars(score.pp.orEmpty()) + PP_SUFFIX_CHARS
        val both = accuracy + textWidth(separator, text.caption)
        return when {
            score.pp != null && both <= room -> true
            accuracy <= room -> false
            else -> null
        }
    }

    /** Высота столбца из выбранных строк; последний скор ниже треугольника не добавляет высоты, они в одном ряду. */
    @Suppress("CyclomaticComplexMethod")
    private fun height(plan: FitPlan, pp: Float = ppSp, name: Float = text.body): Float {
        var total = line(pp) * if (plan.rank && plan.stacked) 2 else 1
        if (plan.avatar || plan.name || plan.country) {
            total += maxOf(
                if (plan.avatar) AVATAR_SIZE.value else 0f,
                if (plan.name) line(name) else 0f,
                if (plan.country) line(text.caption) else 0f,
            )
        }
        if (plan.weekly) total += line(text.caption)
        if (plan.triangle || plan.lastScore) {
            total += SMALL_GAP.value + maxOf(
                if (plan.triangle) TRIANGLE_SIZE.value else 0f,
                if (plan.lastScore) maxOf(COVER_SIZE.value, 2 * line(text.caption)) else 0f,
            )
        }
        if (plan.updated) total += maxOf(REFRESH_SIZE.value, line(text.caption)) + 2 * REFRESH_PADDING.value
        return total
    }
}
