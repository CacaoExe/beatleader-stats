package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize

/** Параметры настройки виджета сравнения, которые размер может не пустить. */
enum class CompareOption { Avatars, Names, Pp, WeeklyChange, Ranks, PpDifference, Wins, LastScore, UpdatedAt }

/** Вид вёрстки виджета сравнения, его выбирает размер. */
enum class CompareShape {
    /** 1x1: только разница PP крупно (нет её в настройке — счёт побед). */
    Tiny,

    /** Низкий и не слишком широкий (2x1): разница PP и счёт. */
    Narrow,

    /** Широкий и низкий (3x1): одна строка «имя, разница у лидера, счёт, имя». */
    Strip,

    /** Две колонки игроков, под ними разница, счёт, последний скор соперника и время обновления. */
    Regular,
}

/** Вид виджета по настоящему размеру в dp. */
fun compareShape(size: DpSize): CompareShape = when {
    size.width < TINY_WIDTH || size.height < TINY_HEIGHT -> CompareShape.Tiny
    size.height >= STRIP_MAX_HEIGHT -> CompareShape.Regular
    size.width >= size.height * STRIP_ASPECT -> CompareShape.Strip
    else -> CompareShape.Narrow
}

/** Сколько сказано в строке последнего скора. */
enum class CompareScoreDetail {
    /** «97.12% vs 96.40%  −0.72%». */
    Full,

    /** «97.12% vs 96.40%». */
    NoDiff,

    /** Только точность соперника. */
    OpponentOnly,
}

/**
 * Что показывать в виджете сравнения и как; единственное место решений, по нему рисуют и Glance-виджет, и превью.
 *
 * @property showWeekly под PP каждого игрока стоит его недельное изменение (только у `Regular`).
 * @property weeklyLabel у недельного изменения есть подпись «this week»; не влезла в колонку — только число.
 * @property diffSp размер разницы PP (у [CompareShape.Tiny] — размер числа, у полосы подбирается по ширине).
 * @property ppSp размер PP игроков в колонках.
 * @property showDiffUnit у разницы есть « pp» (нет у [CompareShape.Tiny]).
 * @property diffPhrase разница словами «▲ 520.50 pp ahead» / «▼ … behind» / «Tied», а не числом со знаком: у `Regular`
 * всегда, у `Narrow`, если фраза помещается по ширине.
 * @property diffDecimals у разницы есть дробная часть (у [CompareShape.Tiny] её убирают, если иначе число мелкое).
 * @property tinyWins в [CompareShape.Tiny] вместо разницы показан счёт: разница выключена.
 * @property hidden включённые параметры, для которых есть данные, но размер их не пустил.
 */
data class CompareLayout(
    val size: DpSize,
    val shape: CompareShape,
    val showAvatars: Boolean,
    val showNames: Boolean,
    val showPp: Boolean,
    val showWeekly: Boolean,
    val weeklyLabel: Boolean,
    val showRanks: Boolean,
    val showPpDifference: Boolean,
    val showWins: Boolean,
    val showLastScore: Boolean,
    val showUpdatedAt: Boolean,
    val scoreDetail: CompareScoreDetail,
    val textSizes: WidgetTextSizes,
    val diffSp: Float,
    val ppSp: Float,
    val showDiffUnit: Boolean,
    val diffPhrase: Boolean,
    val diffDecimals: Boolean,
    val tinyWins: Boolean,
    val padding: Dp,
    val hidden: Set<CompareOption>,
    val contentHeightDp: Float,
    /** Сколько символов (в оценке [chars], жирным подписи) вмещает название карты рядом с обложкой. */
    val songMaxChars: Float,
) {
    /** Верхняя строка колонок: аватар и имя. */
    val showHeader: Boolean get() = showAvatars || showNames
}

/**
 * Решает, какие строки помещаются в [size] (`LocalSize` при `SizeMode.Exact`). Приоритет, когда места не хватает:
 * разница PP, имена, PP игроков, недельное изменение, счёт, ранги, аватары, последний скор, время обновления.
 * Строка, которая не помещается, отбрасывается целиком, а не обрезается; после первой не вошедшей по высоте
 * ниже по приоритету ничего не берётся. Размеры: `Tiny` — разница (или счёт); `Narrow` (2x1) — разница и счёт;
 * `Strip` (3x1) — разница у лидера, имена и счёт; `Regular` — всё.
 *
 * @param ready данные; `null` (нет пары, загрузка) — показывать нечего, кроме сообщения.
 */
fun compareLayout(
    config: CompareWidgetConfig,
    ready: CompareWidgetState.Ready?,
    size: DpSize,
    fontScale: Float = 1f,
): CompareLayout {
    val scale = config.textSize.scale
    val text = WidgetTextSizes(VALUE_BASE * scale, BODY_BASE * scale, CAPTION_BASE * scale)
    val shape = compareShape(size)
    val fit = CompareFitter(config, ready, size, fontScale, text).fit(shape)
    val plan = fit.plan
    return CompareLayout(
        size = size,
        shape = shape,
        showAvatars = plan.avatars,
        showNames = plan.names,
        showPp = plan.pp,
        showWeekly = plan.weekly,
        weeklyLabel = plan.weeklyLabel,
        showRanks = plan.ranks,
        showPpDifference = plan.diff,
        showWins = plan.wins,
        showLastScore = plan.lastScore,
        showUpdatedAt = plan.updated,
        scoreDetail = plan.detail,
        textSizes = text,
        diffSp = fit.diffSp,
        ppSp = fit.ppSp,
        showDiffUnit = plan.diffUnit,
        diffPhrase = plan.diffPhrase,
        diffDecimals = plan.diffDecimals,
        tinyWins = plan.tinyWins,
        padding = if (shape == CompareShape.Tiny) TINY_PADDING else WIDGET_PADDING,
        hidden = if (ready == null) emptySet() else hiddenOptions(config, ready, plan),
        contentHeightDp = fit.contentHeightDp,
        songMaxChars = songMaxChars(size, shape, text.caption, fontScale),
    )
}

// Запас: жирный текст названия в замерах NATIVE чуть шире оценки.
private const val SONG_FIT_MARGIN = 0.95f

private fun songMaxChars(size: DpSize, shape: CompareShape, captionSp: Float, fontScale: Float): Float {
    val padding = if (shape == CompareShape.Tiny) TINY_PADDING else WIDGET_PADDING
    val room = size.width.value - 2 * padding.value - COVER_SIZE.value - SMALL_GAP.value
    return (room / (captionSp * fontScale * BOLD_CHAR_EM) * SONG_FIT_MARGIN).coerceAtLeast(0f)
}

/** Название карты, обрезанное по месту с «…»: Glance не ставит многоточие сам, обе отрисовки берут одну строку. */
internal fun CompareLayout.songText(song: String): String {
    if (chars(song) <= songMaxChars) return song
    var end = song.length
    while (end > 0 && chars(song.substring(0, end).trimEnd()) + 1f > songMaxChars) end--
    return song.substring(0, end).trimEnd() + ELLIPSIS
}

private const val ELLIPSIS = "\u2026"

@Suppress("CyclomaticComplexMethod")
private fun hiddenOptions(
    config: CompareWidgetConfig,
    ready: CompareWidgetState.Ready,
    plan: CompareFitPlan,
): Set<CompareOption> = buildSet {
    if (config.showAvatars && !plan.avatars) add(CompareOption.Avatars)
    if (config.showNames && !plan.names) add(CompareOption.Names)
    if (config.showPp && !plan.pp) add(CompareOption.Pp)
    if (config.showWeeklyChange && ready.hasWeekly && !plan.weekly) add(CompareOption.WeeklyChange)
    if (config.showRanks && !plan.ranks) add(CompareOption.Ranks)
    if (config.showPpDifference && !plan.diff) add(CompareOption.PpDifference)
    val winsShown = plan.wins || plan.tinyWins
    if (config.showWins && ready.wins != null && !winsShown) add(CompareOption.Wins)
    if (config.showLastScore && ready.lastScore != null && !plan.lastScore) add(CompareOption.LastScore)
    if (config.showUpdatedAt && ready.updatedAt != null && !plan.updated) add(CompareOption.UpdatedAt)
}

/** Разница PP так, как её показывает раскладка: у `Tiny` может быть без дробной части. */
internal fun CompareLayout.diffNumber(diff: String): String = if (diffDecimals) diff else ppWithoutDecimals(diff)
