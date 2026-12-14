package io.github.nahaichukplaton.blstats.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/** Размеры треугольника и кнопки обновления (профильный виджет). */
internal val TRIANGLE_SIZE = 56.dp
internal val REFRESH_SIZE = 18.dp
internal val REFRESH_PADDING = 7.dp

/**
 * Образцы размера для превью в экране настройки: приблизительные размеры типичных ячеек лаунчера (около 90 dp в
 * высоту и 90-100 dp в ширину на ячейку за вычетом отступов), а не точные. По ним видно, что поместится в виджет
 * такой раскладки. Настоящий размер поставленного виджета берётся из [WidgetPreviewChoice.Current].
 */
enum class WidgetPreviewSize(val size: DpSize) {
    /** 1x1. */
    Small(DpSize(100.dp, 90.dp)),

    /** 2x1. */
    Narrow(DpSize(180.dp, 90.dp)),

    /** 3x2: размер по умолчанию (`targetCellWidth`/`targetCellHeight` виджета). */
    Medium(DpSize(270.dp, 180.dp)),

    /** 4x1. */
    Wide(DpSize(360.dp, 90.dp)),

    /** 4x3. */
    Large(DpSize(360.dp, 270.dp)),
}

/** Что выбрано для превью: настоящий размер поставленного виджета или образец. */
sealed interface WidgetPreviewChoice {
    data object Current : WidgetPreviewChoice

    data class Preset(val size: WidgetPreviewSize) : WidgetPreviewChoice

    companion object {
        val presets: List<WidgetPreviewChoice> = WidgetPreviewSize.entries.map { Preset(it) }
    }
}

/** Параметры настройки, которые пользователь мог включить, но размер виджета их не пускает. */
enum class WidgetOption { Avatar, Name, Country, WeeklyChange, SkillTriangle, LastScore, UpdatedAt, Stacked }

/** Размеры текста в sp: базовые, умноженные на выбранный масштаб. */
data class WidgetTextSizes(val value: Float, val body: Float, val caption: Float)

/**
 * Что показывать и как расставить. Единственное место, где настройки, данные и размер превращаются в решения:
 * по нему рисуют и виджет (Glance), и превью в экране настройки.
 *
 * @property size настоящий размер виджета, по которому всё решено.
 * @property ppSp размер PP: подбирается под ширину и высоту (не больше `textSizes.value`, пока места мало) и растёт
 * до 1,6 раза, когда места много.
 * @property nameSp размер имени: `textSizes.body`, а на просторном виджете крупнее вместе с [ppSp].
 * @property rankInHeader ранг стоит в шапке после имени ([showRank] при этом истинно).
 * @property lastScorePp в строке последнего скора есть PP; нет — только точность.
 * @property showPpUnit у PP есть « pp» (нет у [WidgetShape.Tiny]).
 * @property ppDecimals у PP есть дробная часть (у [WidgetShape.Tiny] её убирают, если число иначе мельче 14 sp).
 * @property padding отступ содержимого от края: у [WidgetShape.Tiny] уже, чем у остальных.
 * @property showRank ранг показан; его убирают, когда он не помещается ни рядом с PP, ни под ним.
 * @property stacked PP и ранг столбиком; может отличаться от настройки, если иначе не помещается.
 * @property hidden то, что включено в настройке и для чего есть данные, но размер не позволил показать;
 * [WidgetOption.Stacked] стоит здесь, когда расположение PP и ранга пришлось заменить на другое.
 * @property contentHeightDp оценка высоты показанных строк (не больше высоты виджета без отступов).
 * @property weeklyWidthDp ширина, доступная строке недельных изменений.
 */
data class WidgetLayout(
    val size: DpSize,
    val shape: WidgetShape,
    val showAvatar: Boolean,
    val showName: Boolean,
    val showCountry: Boolean,
    val showRank: Boolean,
    val showWeeklyChange: Boolean,
    val showSkillTriangle: Boolean,
    val showLastScore: Boolean,
    val showUpdatedAt: Boolean,
    val stacked: Boolean,
    val alignment: WidgetAlignment,
    val textSizes: WidgetTextSizes,
    val ppSp: Float,
    val nameSp: Float,
    val rankInHeader: Boolean,
    val lastScorePp: Boolean,
    val showPpUnit: Boolean,
    val ppDecimals: Boolean,
    val padding: Dp,
    val hidden: Set<WidgetOption>,
    val contentHeightDp: Float,
    val weeklyWidthDp: Float,
) {
    /** Есть ли верхняя строка с аватаром, именем и страной. */
    val showHeader: Boolean get() = showAvatar || showName || showCountry

    /** Есть ли строка с треугольником и последним скором. */
    val showExtras: Boolean get() = showSkillTriangle || showLastScore
}

/**
 * Решает, какие строки помещаются в [size] (настоящий размер виджета в dp, `LocalSize` при `SizeMode.Exact`).
 * Включённые строки добавляются по приоритету, пока помещаются: PP, имя, ранг, аватар, страна, недельное изменение,
 * время обновления, треугольник и последний скор. Строка, которая не помещается, отбрасывается целиком, а не
 * обрезается. Строка без данных скрывается, даже если включена (и в [WidgetLayout.hidden] не попадает).
 *
 * @param profile данные профиля; `null` (нет профиля или он грузится) — показывать нечего, кроме сообщения.
 * @param fontScale масштаб шрифта системы: текст в sp растёт вместе с ним.
 */
fun widgetLayout(
    config: WidgetConfig,
    profile: WidgetState.Profile?,
    size: DpSize,
    fontScale: Float = 1f,
): WidgetLayout {
    val scale = config.textSize.scale
    val text = WidgetTextSizes(VALUE_BASE * scale, BODY_BASE * scale, CAPTION_BASE * scale)
    val shape = widgetShape(size)
    val fit = Fitter(config, profile, size, fontScale, text).fit(shape)
    val plan = fit.plan
    return WidgetLayout(
        size = size,
        shape = shape,
        showAvatar = plan.avatar,
        showName = plan.name,
        showCountry = plan.country,
        showRank = plan.rank,
        showWeeklyChange = plan.weekly,
        showSkillTriangle = plan.triangle,
        showLastScore = plan.lastScore,
        showUpdatedAt = plan.updated,
        stacked = plan.stacked,
        alignment = config.alignment,
        textSizes = text,
        ppSp = fit.ppSp,
        nameSp = fit.nameSp,
        rankInHeader = plan.rankInHeader,
        lastScorePp = plan.lastScorePp,
        showPpUnit = plan.ppUnit,
        ppDecimals = plan.ppDecimals,
        padding = if (shape == WidgetShape.Tiny) TINY_PADDING else WIDGET_PADDING,
        hidden = if (profile == null) emptySet() else hiddenOptions(config, profile, plan),
        contentHeightDp = fit.contentHeightDp,
        weeklyWidthDp = fit.weeklyWidthDp,
    )
}

@Suppress("CyclomaticComplexMethod")
private fun hiddenOptions(config: WidgetConfig, profile: WidgetState.Profile, plan: FitPlan): Set<WidgetOption> =
    buildSet {
        if (config.showAvatar && !plan.avatar) add(WidgetOption.Avatar)
        if (config.showName && !plan.name) add(WidgetOption.Name)
        if (config.showCountry && profile.country != null && !plan.country) add(WidgetOption.Country)
        if (config.showWeeklyChange && weeklyCandidates(profile).isNotEmpty() && !plan.weekly) {
            add(WidgetOption.WeeklyChange)
        }
        if (config.showSkillTriangle && profile.skills != null && !plan.triangle) add(WidgetOption.SkillTriangle)
        if (config.showLastScore && profile.lastScore != null && !plan.lastScore) add(WidgetOption.LastScore)
        if (config.showUpdatedAt && profile.updatedAt != null && !plan.updated) add(WidgetOption.UpdatedAt)
        if ((config.arrangement == WidgetArrangement.Stacked) != plan.stacked) add(WidgetOption.Stacked)
    }

private val DECIMALS = Regex("[.,][0-9]{2}$")

/** PP без дробной части: «9,083.81» -> «9,083» (две цифры после последнего разделителя; «9,083» не трогаем). */
internal fun ppWithoutDecimals(pp: String): String = pp.replace(DECIMALS, "")

/** Число PP так, как его показывает раскладка: у `Tiny` может быть без дробной части. */
internal fun WidgetLayout.ppNumber(pp: String): String = if (ppDecimals) pp else ppWithoutDecimals(pp)
