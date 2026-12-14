package io.github.nahaichukplaton.blstats.widget

/**
 * Выключенные параметры, которые в этом размере показались бы сами и не ухудшили бы [current]. Общий поиск обоих
 * виджетов: каждый вид даёт свои параметры, включение, раскладку и понятие «хуже».
 *
 * @param enable конфиг с включённым параметром; `null` — параметр уже включён или не переключатель.
 * @param layoutOf раскладка по конфигу.
 * @param isHidden размер не пустил параметр в раскладку.
 * @param degrades раскладка [after] хуже [before]: пропала показанная строка и тому подобное.
 */
@Suppress("LongParameterList")
internal fun <O, C, L> fittingOptions(
    options: List<O>,
    config: C,
    current: L,
    enable: (C, O) -> C?,
    layoutOf: (C) -> L,
    isHidden: (L, O) -> Boolean,
    degrades: (after: L, before: L) -> Boolean,
): Set<O> = options.filterTo(mutableSetOf()) { option ->
    val enabled = enable(config, option) ?: return@filterTo false
    val after = layoutOf(enabled)
    !isHidden(after, option) && !degrades(after, current)
}
