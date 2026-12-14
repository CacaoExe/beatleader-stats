package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison

/**
 * Что обновить для поставленных виджетов сравнения.
 *
 * @property profiles игроки пары, которых ещё нет среди обновляемых виджетами профиля, и на которых хватило места в
 * [MAX_WIDGET_PLAYERS] (по запросу профиля каждый).
 * @property opponent соперник, чей последний скор нужно обновить (один запрос), и тот, чей скор на той же карте
 * нужен ([CompareScoreTarget.meId], ещё один запрос); `null`, если никому не нужно или соперник не вошёл в лимит.
 * @property staleConfigIds ID сохранённых настроек, виджетов под которыми уже нет.
 */
data class CompareTargets(
    val profiles: List<String>,
    val opponent: CompareScoreTarget?,
    val staleConfigIds: Set<Int>,
)

/** [refreshLatest] — `false`, если последний скор соперника за эту проверку уже обновил виджет профиля. */
data class CompareScoreTarget(val opponentId: String, val meId: String, val refreshLatest: Boolean = true)

/**
 * Игроки виджетов сравнения. Профили пары считаются в тот же потолок [MAX_WIDGET_PLAYERS], что и игроки виджетов
 * профиля ([alreadyRefreshed]): сначала профили, потом пара; игрок пары, уже обновляемый профилем, ничего не стоит.
 * Скор соперника (и мой скор на карте) обновляется, только если его профиль вошёл в лимит; [alreadyScored] — игроки,
 * чей последний скор виджет профиля уже обновил: второго запроса на него нет.
 */
@Suppress("LongParameterList") // входы одного расчёта
fun compareWidgetTargets(
    widgetIds: List<Int>,
    configs: Map<Int, CompareWidgetConfig>,
    pin: PinnedComparison?,
    myPlayerId: String?,
    alreadyRefreshed: List<String>,
    alreadyScored: Set<String> = emptySet(),
): CompareTargets {
    val stale = configs.keys - widgetIds.toSet()
    if (widgetIds.isEmpty() || pin == null) return CompareTargets(emptyList(), null, stale)
    val room = (MAX_WIDGET_PLAYERS - alreadyRefreshed.size).coerceAtLeast(0)
    val pair = listOf(pin.playerAId, pin.playerBId).distinct()
    val added = pair.filter { it !in alreadyRefreshed }.take(room)
    val covered = alreadyRefreshed + added
    val sides = compareSides(pin, myPlayerId)
    val wantsScore = widgetIds.any { (configs[it] ?: CompareWidgetConfig()).showLastScore }
    val opponent = CompareScoreTarget(sides.opponentId, sides.meId, refreshLatest = sides.opponentId !in alreadyScored)
        .takeIf { wantsScore && it.opponentId in covered }
    return CompareTargets(added, opponent, stale)
}
