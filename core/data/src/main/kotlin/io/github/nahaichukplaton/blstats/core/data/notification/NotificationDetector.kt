package io.github.nahaichukplaton.blstats.core.data.notification

import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.Score

/**
 * Что нужно знать детектору помимо ленты: скор закреплённого игрока на карте и лучший скор подписанного.
 * Реализация ходит в сеть; `null` — «нет данных» (не играл или запрос не удался).
 */
interface ScoreLookup {
    /** Скор закреплённого игрока на карте [key]. */
    suspend fun myScoreOn(key: LeaderboardKey): Score?

    /** Лучший по PP скор игрока [playerId]. */
    suspend fun bestScoreOf(playerId: String): Score?
}

/**
 * Уведомление, которое нужно показать.
 *
 * @property mine скор закреплённого игрока, который побит; только у [NotificationType.BeatenScore].
 */
data class NotificationAlert(
    val type: NotificationType,
    val followed: FollowedScore,
    val mine: Score? = null,
)

/**
 * Итог проверки.
 *
 * @property all все найденные уведомления, новые первыми, без лимита: их записывает история.
 * @property shown уведомления к показу: первые из [all], не больше лимита.
 * @property baselines отметки, которые нужно сохранить.
 */
data class DetectionResult(
    val all: List<NotificationAlert>,
    val shown: List<NotificationAlert>,
    val baselines: Map<String, PlayerBaseline>,
) {
    /** Сколько уведомлений не поместилось в лимит: о них говорит сводка. */
    val overflow: Int get() = all.size - shown.size
}

/**
 * Находит в ленте подписок то, о чём нужно уведомить. Чистая логика: сеть спрятана за [ScoreLookup].
 *
 * Правила:
 * - у игрока без отметки (первая проверка после включения или новая подписка) отметка только ставится;
 * - новым считается скор свежее отметки;
 * - один скор даёт одно уведомление: побитый скор важнее, чем лучший по PP, он важнее, чем просто новый;
 * - показывается не больше [maxAlerts] уведомлений за проход, но в [DetectionResult.all] попадают все найденные;
 *   запросов к сети не больше [maxLookups] (лимиты BeatLeader);
 *   один и тот же запрос (карта, игрок) в проходе делается один раз;
 * - отметки игроков, которых в ленте нет, сохраняются.
 */
class NotificationDetector(
    private val maxAlerts: Int = DEFAULT_MAX_ALERTS,
    private val maxLookups: Int = DEFAULT_MAX_LOOKUPS,
) {
    suspend fun detect(
        ownerId: String,
        settings: NotificationSettings,
        feed: List<FollowedScore>,
        baselines: Map<String, PlayerBaseline>,
        lookup: ScoreLookup,
    ): DetectionResult {
        val updated = baselines.toMutableMap()
        val fresh = mutableListOf<NewScore>()
        feed.filter { it.player.id != ownerId }.groupBy { it.player.id }.forEach { (playerId, scores) ->
            val previous = baselines[playerId]
            updated[playerId] = scores.toBaseline(previous)
            if (previous != null) fresh += scores.newSince(previous)
        }
        if (!settings.enabled) return DetectionResult(emptyList(), emptyList(), updated)

        val classifier = Classifier(settings, lookup, maxLookups)
        val newestFirst = compareByDescending<NewScore> { it.followed.score.postedAt }
            .thenByDescending { it.followed.score.id }
        val alerts = fresh.sortedWith(newestFirst).mapNotNull { classifier.classify(it) }
        return DetectionResult(alerts, alerts.take(maxAlerts), updated)
    }

    private class Classifier(
        private val settings: NotificationSettings,
        private val lookup: ScoreLookup,
        private val maxLookups: Int,
    ) {
        private var lookups = 0
        private val mine = mutableMapOf<LeaderboardKey, Score?>()
        private val best = mutableMapOf<String, Score?>()

        suspend fun classify(item: NewScore): NotificationAlert? {
            val followed = item.followed
            val beaten = if (settings.isActive(NotificationType.BeatenScore)) beatenScore(followed.score) else null
            return when {
                beaten != null -> NotificationAlert(NotificationType.BeatenScore, followed, beaten)
                isTopPp(item) -> NotificationAlert(NotificationType.TopPpPlay, followed)
                settings.isActive(NotificationType.NewScore) -> NotificationAlert(NotificationType.NewScore, followed)
                else -> null
            }
        }

        /** Мой скор на этой карте, если подписанный игрок его побил. */
        private suspend fun beatenScore(theirs: Score): Score? =
            cached(mine, theirs.key) { lookup.myScoreOn(theirs.key) }?.takeIf { theirs.isBetterThan(it) }

        private suspend fun isTopPp(item: NewScore): Boolean =
            item.beatsKnownPp && settings.isActive(NotificationType.TopPpPlay) && isPersonalBest(item.followed.score)

        private suspend fun isPersonalBest(score: Score): Boolean {
            val top = cached(best, score.playerId) { lookup.bestScoreOf(score.playerId) }
            return top != null && (top.id == score.id || top.pp <= score.pp)
        }

        /** Запрос в рамках лимита; результат (в том числе «нет данных») запоминается до конца прохода. */
        private suspend fun <K, V> cached(cache: MutableMap<K, V?>, key: K, fetch: suspend () -> V?): V? =
            when {
                key in cache -> cache[key]
                lookups >= maxLookups -> null
                else -> {
                    lookups++
                    fetch().also { cache[key] = it }
                }
            }
    }

    private companion object {
        const val DEFAULT_MAX_ALERTS = 5
        const val DEFAULT_MAX_LOOKUPS = 10
    }
}

private fun Score.isBetterThan(other: Score): Boolean =
    if (difficulty.ranked) pp > other.pp else modifiedScore > other.modifiedScore

private fun Score.isNewerThan(baseline: PlayerBaseline): Boolean =
    postedAt > baseline.lastPostedAt || (postedAt == baseline.lastPostedAt && id > baseline.lastScoreId)

private fun List<FollowedScore>.toBaseline(previous: PlayerBaseline?): PlayerBaseline {
    val latest = maxWith(compareBy({ it.score.postedAt }, { it.score.id })).score
    val maxPp = maxOf(previous?.maxPp ?: 0.0, maxOf { it.score.pp })
    return if (previous == null || latest.isNewerThan(previous)) {
        PlayerBaseline(latest.postedAt, latest.id, maxPp)
    } else {
        previous.copy(maxPp = maxPp)
    }
}

/** Скоры свежее [previous], от старых к новым; PP сравнивается с лучшим из уже виденного. */
private fun List<FollowedScore>.newSince(previous: PlayerBaseline): List<NewScore> {
    var knownPp = previous.maxPp
    return filter { it.score.isNewerThan(previous) }
        .sortedWith(compareBy({ it.score.postedAt }, { it.score.id }))
        .map { followed ->
            NewScore(followed, beatsKnownPp = followed.score.pp > 0 && followed.score.pp > knownPp)
                .also { knownPp = maxOf(knownPp, followed.score.pp) }
        }
}

/** Новый скор и признак «PP выше всего, что видели у игрока раньше». */
private class NewScore(val followed: FollowedScore, val beatsKnownPp: Boolean)
