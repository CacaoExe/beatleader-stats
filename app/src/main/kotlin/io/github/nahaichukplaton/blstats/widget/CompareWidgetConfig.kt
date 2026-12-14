package io.github.nahaichukplaton.blstats.widget

import kotlinx.serialization.Serializable

/** Куда ведёт нажатие на виджет сравнения. */
enum class CompareTapAction { OpenApp, OpenComparison, OpenOpponentScore }

/**
 * Настройки одного виджета сравнения; хранятся по `appWidgetId` отдельно от виджета профиля
 * (см. [CompareWidgetConfigStore]). Какая пара показана, виджет не хранит: это закреплённая пара из «Сравнения».
 *
 * @property backgroundOpacity непрозрачность фона от 0 до 1; у [WidgetBackground.Transparent] не используется.
 * @property transparentText цвет текста при [WidgetBackground.Transparent].
 * @property showPp PP каждого игрока (не разница).
 * @property showPpDifference разница PP: фраза «ahead / behind / Tied» или число со знаком (зависит от размера).
 * @property showWeeklyChange изменение PP каждого игрока за неделю под его PP (только в большом виде).
 * @property showWins счёт побед на общих картах (только из кэша сравнения).
 * @property showLastScore последний скор соперника и мой скор на той же карте.
 */
@Serializable
data class CompareWidgetConfig(
    val background: WidgetBackground = WidgetBackground.AppTheme,
    val backgroundOpacity: Float = WidgetConfig.DEFAULT_OPACITY,
    val transparentText: WidgetTransparentText = WidgetTransparentText.Light,
    val textSize: WidgetTextSize = WidgetTextSize.Medium,
    val showAvatars: Boolean = true,
    val showNames: Boolean = true,
    val showPp: Boolean = true,
    val showWeeklyChange: Boolean = true,
    val showRanks: Boolean = true,
    val showPpDifference: Boolean = true,
    val showWins: Boolean = true,
    val showLastScore: Boolean = true,
    val showUpdatedAt: Boolean = true,
    val tapAction: CompareTapAction = CompareTapAction.OpenApp,
) {
    /** Значения из хранилища приводятся к допустимым: непрозрачность из файла может выйти за 0..1. */
    fun sanitized(): CompareWidgetConfig = copy(
        backgroundOpacity = backgroundOpacity.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
            ?: WidgetConfig.DEFAULT_OPACITY,
    )
}
