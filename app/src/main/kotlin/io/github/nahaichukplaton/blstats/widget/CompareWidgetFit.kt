package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.DpSize

/** Какие строки показаны; заполняется [CompareFitter]. */
internal class CompareFitPlan {
    var avatars = false
    var names = false
    var pp = false
    var weekly = false
    var weeklyLabel = false
    var ranks = false
    var diff = false
    var wins = false
    var lastScore = false
    var updated = false
    var detail = CompareScoreDetail.Full
    var diffUnit = true
    var diffDecimals = true
    var diffPhrase = false
    var tinyWins = false
}

internal class CompareFit(
    val plan: CompareFitPlan,
    val diffSp: Float,
    val ppSp: Float,
    val contentHeightDp: Float,
)

// Размер PP игроков в колонках относительно крупного числа: колонка вдвое уже виджета.
private const val PLAYER_PP_SCALE = 0.8f

// Символов в « vs » и в «not played» (строки `widget_compare_vs`, `widget_compare_not_played`).
private const val VS_CHARS = 4f
private const val NOT_PLAYED_CHARS = 10f

// Пробел между точностью и разницей в строке скора.
private const val DIFF_GAP_CHARS = 2f

/**
 * Оценка по размерам в dp, какие из включённых строк помещаются; оценки те же, что у `Fitter` виджета профиля
 * (строка `LINE_HEIGHT` размера шрифта, символ [CHAR_EM], жирный [BOLD_CHAR_EM]), с запасом в сторону «скрыть».
 */
@Suppress("TooManyFunctions")
internal class CompareFitter(
    private val config: CompareWidgetConfig,
    private val ready: CompareWidgetState.Ready?,
    size: DpSize,
    private val fontScale: Float,
    private val text: WidgetTextSizes,
) {
    private val padding = if (compareShape(size) == CompareShape.Tiny) TINY_PADDING.value else WIDGET_PADDING.value
    private val width = size.width.value - 2 * padding
    private val budget = size.height.value - 2 * padding
    private val columnWidth = (width - SMALL_GAP.value) / 2

    private val wantsDiff = config.showPpDifference && ready != null
    private val wantsNames = config.showNames && ready != null
    private val wantsPp = config.showPp && ready != null
    private val wantsWeekly = config.showWeeklyChange && ready?.hasWeekly == true
    private val wantsRanks = config.showRanks && ready != null
    private val wantsAvatars = config.showAvatars && ready != null
    private val wantsWins = config.showWins && ready?.wins != null
    private val wantsLastScore = config.showLastScore && ready?.lastScore != null
    private val wantsUpdated = config.showUpdatedAt && ready?.updatedAt != null

    fun fit(shape: CompareShape): CompareFit = when (shape) {
        CompareShape.Tiny -> tiny()
        CompareShape.Narrow -> narrow()
        CompareShape.Strip -> strip()
        CompareShape.Regular -> regular()
    }

    private fun line(sp: Float) = sp * fontScale * LINE_HEIGHT

    private fun textWidth(chars: Float, sp: Float, em: Float = CHAR_EM) = chars * sp * fontScale * em

    private fun diffString(decimals: Boolean = true): String =
        ready?.ppDifference?.text.orEmpty().let { if (decimals) it else ppWithoutDecimals(it) }

    /**
     * Символов во фразе. Тексты повторяют строки `widget_compare_ahead` («▲ %1$s pp ahead»), `widget_compare_behind`
     * («▼ %1$s pp behind») и `widget_compare_tied` («Tied»); расхождение ловит `CompareWidgetPreviewFitTest`.
     */
    private fun phraseChars(): Float = when (ready?.ppDifference?.trend) {
        WidgetTrend.Up -> chars("\u25B2 ${ready.ppDifference.amount} pp ahead")
        WidgetTrend.Down -> chars("\u25BC ${ready.ppDifference.amount} pp behind")
        else -> chars("Tied")
    }

    private fun diffWidth(sp: Float, unit: Boolean = true, decimals: Boolean = true, phrase: Boolean = false) =
        if (phrase) {
            textWidth(phraseChars(), sp, BOLD_CHAR_EM)
        } else {
            textWidth(chars(diffString(decimals)) + if (unit) PP_SUFFIX_CHARS else 0f, sp, BOLD_CHAR_EM)
        }

    private fun winsWidth(sp: Float) = textWidth(chars(ready?.wins.orEmpty()), sp, BOLD_CHAR_EM)

    private fun nameWidth(name: String, sp: Float = text.body) = textWidth(chars(name), sp, BOLD_CHAR_EM)

    private fun namesWidest() = maxOf(nameWidth(ready?.a?.name.orEmpty()), nameWidth(ready?.b?.name.orEmpty()))

    /** Самый крупный размер разницы, который влезает в [room] по ширине и в высоту. */
    private fun diffSpFor(
        room: Float,
        unit: Boolean = true,
        decimals: Boolean = true,
        cap: Float = text.value,
        phrase: Boolean = false,
    ): Float {
        val wide = diffWidth(cap, unit, decimals, phrase)
        val byWidth = if (wide <= room || wide <= 0f) cap else cap * room / wide * FIT_MARGIN
        val byHeight = budget / (fontScale * LINE_HEIGHT)
        return minOf(cap, byWidth, byHeight).coerceAtLeast(MIN_PP_SP)
    }

    /** `Tiny`: число крупнее всего, что влезает; не читается — дробная часть убирается. */
    private fun tiny(): CompareFit {
        val plan = CompareFitPlan().apply { diffUnit = false }
        if (!wantsDiff) {
            plan.tinyWins = wantsWins
            val sp = if (wantsWins) tinyWinsSp() else text.value
            return CompareFit(plan, sp, text.value, if (wantsWins) line(sp) else 0f)
        }
        val withDecimals = diffSpFor(width, unit = false, cap = text.value * MAX_UPSCALE)
        val withoutDecimals = diffSpFor(width, unit = false, decimals = false, cap = text.value * MAX_UPSCALE)
        val keep = withDecimals >= READABLE_TINY_SP || withoutDecimals <= withDecimals
        val sp = if (keep) withDecimals else withoutDecimals
        plan.diff = true
        plan.diffDecimals = keep
        return CompareFit(plan, sp, text.value, line(sp))
    }

    /** `Narrow` (2x1): разница, потом счёт, если помещается по высоте и ширине. */
    private fun narrow(): CompareFit {
        val plan = CompareFitPlan()
        val phraseSp = diffSpFor(width, phrase = true)
        // Фраза, если она не мельче основного текста; иначе число со знаком.
        plan.diffPhrase = wantsDiff && phraseSp >= text.body
        val diffSp = if (plan.diffPhrase) phraseSp else diffSpFor(width)
        var used = 0f
        if (wantsDiff) {
            plan.diff = true
            used = line(diffSp)
        }
        if (wantsWins && used + line(text.body) <= budget && winsWidth(text.body) <= width) {
            plan.wins = true
            used += line(text.body)
        }
        return CompareFit(plan, diffSp, text.value, used)
    }

    /**
     * `Strip` (3x1): разница, имена, счёт; пока имена не вошли по ширине, разница сжимается шагами [STRIP_SCALES].
     * Имена входят обе сразу или не входят вовсе.
     */
    private fun strip(): CompareFit {
        val rowFits = line(text.body) <= budget
        val sp = stripSp(rowFits)
        val plan = CompareFitPlan()
        var used = 0f
        if (wantsDiff) {
            plan.diff = true
            used += diffWidth(sp) + SMALL_GAP.value
        }
        plan.names = wantsNames && rowFits && used + namesCost() <= width
        if (plan.names) used += namesCost()
        plan.wins = wantsWins && rowFits && used + winsWidth(text.body) + SMALL_GAP.value <= width
        val rowHeight = maxOf(
            if (plan.diff) line(sp) else 0f,
            if (plan.names || plan.wins) line(text.body) else 0f,
        )
        return CompareFit(plan, sp, text.value, rowHeight)
    }

    /** Размер разницы в полосе: самый крупный шаг [STRIP_SCALES], с которым помещаются имена, иначе самый мелкий. */
    private fun stripSp(rowFits: Boolean): Float {
        val base = diffSpFor(width)
        val scales = STRIP_SCALES.map { (base * it).coerceAtLeast(MIN_PP_SP) }.distinct()
        val diffCost = { sp: Float -> if (wantsDiff) diffWidth(sp) + SMALL_GAP.value else 0f }
        return scales.firstOrNull { !wantsNames || !rowFits || diffCost(it) + namesCost() <= width } ?: scales.last()
    }

    private fun namesCost() =
        nameWidth(ready?.a?.name.orEmpty()) + nameWidth(ready?.b?.name.orEmpty()) + 2 * SMALL_GAP.value

    /** Размер счёта в `Tiny`, когда разница выключена. */
    private fun tinyWinsSp(): Float {
        val wide = winsWidth(text.value)
        val byWidth = if (wide <= 0f) Float.MAX_VALUE else text.value * width / wide * FIT_MARGIN
        return minOf(text.value * MAX_UPSCALE, byWidth, budget / (fontScale * LINE_HEIGHT)).coerceAtLeast(MIN_PP_SP)
    }

    private fun regular(): CompareFit {
        val plan = CompareFitPlan().apply { diffPhrase = true }
        var open = true
        val diffSp = diffSpFor(width, phrase = true)
        val ppSp = playerPpSp()

        // Высота, которой не хватило, закрывает всё ниже по приоритету; не хватившая ширина — только эту строку.
        fun add(wanted: Boolean, widthOk: () -> Boolean = { true }, set: CompareFitPlan.(Boolean) -> Unit) {
            if (!wanted || !open) return
            plan.set(true)
            when {
                !widthOk() -> plan.set(false)
                height(plan, diffSp, ppSp) > budget -> {
                    plan.set(false)
                    open = false
                }
            }
        }

        add(wantsDiff) { diff = it }
        add(wantsNames, { namesWidest() <= columnWidth }) { names = it }
        add(wantsPp, { ppSp != null }) { pp = it }
        add(wantsWeekly, { weeklyWidth(label = false) <= columnWidth }) { weekly = it }
        plan.weeklyLabel = plan.weekly && weeklyWidth(label = true) <= columnWidth
        add(wantsWins, { winsWidth(text.body) <= width }) { wins = it }
        add(wantsRanks, { ranksWidest() <= columnWidth }) { ranks = it }
        add(wantsAvatars, { headerWidth(plan) <= columnWidth }) { avatars = it }
        add(wantsLastScore, { scoreDetail() != null }) { lastScore = it }
        if (plan.lastScore) plan.detail = checkNotNull(scoreDetail())
        add(wantsUpdated, { textWidth(UPDATED_CHARS, text.caption) <= width }) { updated = it }
        return CompareFit(plan, diffSp, ppSp ?: text.value, height(plan, diffSp, ppSp))
    }

    /** Размер PP игрока в колонке; `null`, если даже самый мелкий не влезает в колонку. */
    private fun playerPpSp(): Float? {
        val base = text.value * PLAYER_PP_SCALE
        val widest = maxOf(ppWidth(ready?.a?.pp.orEmpty(), base), ppWidth(ready?.b?.pp.orEmpty(), base))
        val sp = if (widest <= columnWidth || widest <= 0f) base else base * columnWidth / widest * COLUMN_FIT_MARGIN
        return sp.takeIf { it >= MIN_PP_SP }
    }

    /** Самая широкая из двух строк недельного изменения: «+60.10 pp» и, если [label], ещё «this week». */
    private fun weeklyWidth(label: Boolean): Float {
        val captionSp = text.caption * fontScale
        return listOfNotNull(ready?.a?.weeklyPp, ready?.b?.weeklyPp).maxOfOrNull {
            val parts = listOf(WidgetChangePart.Pp(it)) + if (label) listOf(WidgetChangePart.ThisWeek) else emptyList()
            widthDp(parts, captionSp)
        } ?: 0f
    }

    private fun ppWidth(pp: String, sp: Float) = textWidth(chars(pp) + PP_SUFFIX_CHARS, sp, BOLD_CHAR_EM)

    private fun ranksWidest() = maxOf(
        textWidth(chars(ready?.a?.rank.orEmpty()), text.caption, BOLD_CHAR_EM),
        textWidth(chars(ready?.b?.rank.orEmpty()), text.caption, BOLD_CHAR_EM),
    )

    /** Ширина верха колонки: аватар и имя. */
    private fun headerWidth(plan: CompareFitPlan): Float {
        val parts = buildList {
            if (plan.avatars) add(AVATAR_SIZE.value)
            if (plan.names) add(namesWidest())
        }
        return parts.sum() + (parts.size - 1).coerceAtLeast(0) * SMALL_GAP.value
    }

    /** Самая полная запись последнего скора, которая помещается рядом с обложкой; `null` — даже точность не влезает. */
    private fun scoreDetail(): CompareScoreDetail? {
        val score = ready?.lastScore ?: return null
        val room = width - COVER_SIZE.value - SMALL_GAP.value
        val opponent = chars(score.opponentAccuracy)
        val mine = when (val mine = score.mine) {
            is CompareMyScore.Played -> chars(mine.accuracy)
            CompareMyScore.NotPlayed -> NOT_PLAYED_CHARS
            CompareMyScore.Unknown -> 0f
        }
        val diff = (score.mine as? CompareMyScore.Played)?.let { DIFF_GAP_CHARS + chars(it.diff.text) } ?: 0f
        fun fits(chars: Float) = textWidth(chars, text.caption) <= room
        val noDiff = opponent + if (score.mine == CompareMyScore.Unknown) 0f else VS_CHARS + mine
        return when {
            fits(noDiff + diff) -> CompareScoreDetail.Full
            fits(noDiff) -> CompareScoreDetail.NoDiff
            fits(opponent) -> CompareScoreDetail.OpponentOnly
            else -> null
        }
    }

    /** Высота столбца из выбранных строк. */
    @Suppress("CyclomaticComplexMethod")
    private fun height(plan: CompareFitPlan, diffSp: Float, ppSp: Float?): Float {
        var total = 0f
        if (plan.avatars || plan.names) {
            total += maxOf(if (plan.avatars) AVATAR_SIZE.value else 0f, if (plan.names) line(text.body) else 0f)
        }
        if (plan.pp) total += line(checkNotNull(ppSp))
        if (plan.weekly) total += line(text.caption)
        if (plan.ranks) total += line(text.caption)
        if (plan.diff) total += line(diffSp)
        if (plan.wins) total += line(text.body)
        if (plan.lastScore) total += SMALL_GAP.value + maxOf(COVER_SIZE.value, 2 * line(text.caption))
        if (plan.updated) total += line(text.caption) + SMALL_GAP.value
        return total
    }
}

// Колонка сжимает PP до своей ширины; настоящий текст там оказался шире оценки примерно на 1% (тест NATIVE).
private const val COLUMN_FIT_MARGIN = 0.97f
