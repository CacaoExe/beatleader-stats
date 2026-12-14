package io.github.nahaichukplaton.blstats.widget

/**
 * Внешний вид виджета, общий для профиля и сравнения: фон, его непрозрачность и цвет текста на прозрачном фоне.
 * Цвета и подложку решают [widgetColors] и [widgetBackdrop], им больше ничего из настройки не нужно.
 */
data class WidgetAppearance(
    val background: WidgetBackground,
    val backgroundOpacity: Float,
    val transparentText: WidgetTransparentText,
)

/** Расширение, а не свойство класса: так оно не попадает в сохранённый JSON настройки. */
val WidgetConfig.appearance: WidgetAppearance
    get() = WidgetAppearance(background, backgroundOpacity, transparentText)

/** См. [WidgetConfig.appearance]. */
val CompareWidgetConfig.appearance: WidgetAppearance
    get() = WidgetAppearance(background, backgroundOpacity, transparentText)
