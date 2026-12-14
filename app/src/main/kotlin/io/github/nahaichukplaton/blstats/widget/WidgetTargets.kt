package io.github.nahaichukplaton.blstats.widget

/** Сколько разных игроков за проверку обновляют виджеты: потолок запросов профилей (и столько же скоров). */
const val MAX_WIDGET_PLAYERS = 10

/**
 * Кого обновлять для поставленных виджетов.
 *
 * @property profiles уникальные ID игроков (не больше [MAX_WIDGET_PLAYERS]), профиль каждого — один запрос.
 * @property lastScores те из [profiles], чей последний скор нужен виджету (ещё один запрос на игрока).
 * @property staleConfigIds ID сохранённых настроек, виджетов под которыми уже нет (`onDeleted` могли пропустить).
 */
data class WidgetTargets(
    val profiles: List<String>,
    val lastScores: Set<String>,
    val staleConfigIds: Set<Int>,
)

/**
 * Игроки виджетов: у виджета без настройки и с «My profile» это [myPlayerId] (без него такой виджет пропускается).
 * Порядок — по первому виджету, поэтому при превышении [MAX_WIDGET_PLAYERS] отбрасываются игроки самых новых виджетов.
 */
fun widgetTargets(
    widgetIds: List<Int>,
    configs: Map<Int, WidgetConfig>,
    myPlayerId: String?,
): WidgetTargets {
    val shown = widgetIds.sorted().mapNotNull { id ->
        val config = configs[id] ?: WidgetConfig()
        (config.playerId ?: myPlayerId)?.let { it to config.showLastScore }
    }
    val profiles = shown.map { it.first }.distinct().take(MAX_WIDGET_PLAYERS)
    val lastScores = shown.filter { it.second && it.first in profiles }.map { it.first }.toSet()
    return WidgetTargets(profiles, lastScores, staleConfigIds = configs.keys - widgetIds.toSet())
}
