package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import java.time.Instant

/** Строка плоского списка ленты: заголовок автора или карточка скора. */
internal sealed interface FeedEntry {
    /** Ключ строки в `LazyColumn` и в трекере появления. */
    val key: String

    /**
     * Заголовок группы подряд идущих скоров одного игрока. [postedAt] — время самого свежего скора группы.
     * [oldestScoreKey] — ключ карточки самого старого скора группы; по нему заголовок группы из кэша не
     * играет появление заново, когда сверху добавился новый скор того же автора.
     */
    data class Header(
        val player: FollowedPlayer,
        val postedAt: Instant,
        val oldestScoreKey: String,
        override val key: String,
    ) : FeedEntry

    /** Карточка скора; [showTime] — подпись со временем над ней (у первой в группе время стоит в заголовке). */
    data class Card(val item: FollowedScore, val showTime: Boolean) : FeedEntry {
        override val key: String get() = item.listKey()
    }
}

/**
 * Раскладывает ленту в плоский список: заголовок автора и его карточки. Группируются только соседние скоры
 * одного игрока, порядок ленты сохраняется. Ключ заголовка — `author:<playerId>:<id самого старого скора группы>`:
 * новый скор того же автора сверху его не меняет.
 */
internal fun feedEntries(items: List<FollowedScore>): List<FeedEntry> {
    val result = ArrayList<FeedEntry>(items.size + 1)
    var start = 0
    while (start < items.size) {
        val playerId = items[start].player.id
        var end = start + 1
        while (end < items.size && items[end].player.id == playerId) end++
        val oldest = items[end - 1]
        result += FeedEntry.Header(
            player = items[start].player,
            postedAt = items[start].score.postedAt,
            oldestScoreKey = oldest.listKey(),
            key = "author:$playerId:${oldest.score.id}",
        )
        for (index in start until end) result += FeedEntry.Card(items[index], showTime = index > start)
        start = end
    }
    return result
}

/** Ключи строк, что уже были в кэше: карточки из [cachedKeys] и заголовки их групп. */
internal fun cachedEntryKeys(entries: List<FeedEntry>, cachedKeys: Set<String>?): Set<String>? =
    cachedKeys?.let { cached ->
        entries.filter { entry ->
            when (entry) {
                is FeedEntry.Header -> entry.oldestScoreKey in cached
                is FeedEntry.Card -> entry.key in cached
            }
        }.map { it.key }.toSet()
    }
