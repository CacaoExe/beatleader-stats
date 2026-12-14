package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Player

/** Вкладка экрана: лента скоров подписок и их рейтинг по PP. */
enum class FollowedActivityTab { Scores, Ranking }

/** Чей профиль закреплён: от этого зависит, чьи подписки показывать. */
sealed interface FollowedOwner {
    /** Закреплённый профиль ещё не прочитан. */
    data object Unknown : FollowedOwner

    data object NotPinned : FollowedOwner

    data class Pinned(val id: String) : FollowedOwner
}

/** Ключ строки ленты в списке и в трекере появления. */
internal fun FollowedScore.listKey(): String = "score:${score.id}"

/** Ключ строки рейтинга в списке и в трекере появления. */
internal fun Player.listKey(): String = "player:$id"

/**
 * Состояние одной вкладки.
 *
 * @property cachedKeys ключи строк, что были в базе при первом показе вкладки, до обновления; `null`, пока
 * список не прочитан. Эти строки появляются сразу, без анимации.
 * @property isLoading идёт обновление этой вкладки.
 * @property isUserRefreshing обновление запустил пользователь (свайп или «Повторить»): на нём крутится кружок
 * pull-to-refresh. Автоматическое обновление при открытии его не ставит, там видна только полоса прогресса.
 * @property hasRefreshed обновление хоть раз завершилось.
 * @property progress последний прогресс обновления.
 * @property error причина, если обновление не удалось целиком; частичные ошибки сюда не попадают.
 */
data class FollowedTabState<T>(
    val items: List<T> = emptyList(),
    val cachedKeys: Set<String>? = null,
    val isLoading: Boolean = false,
    val isUserRefreshing: Boolean = false,
    val hasRefreshed: Boolean = false,
    val progress: FollowedLoadProgress? = null,
    val error: DataError? = null,
) {
    /**
     * Показывать ли полосу прогресса. `isDone` у первого прогресса с `total = 0` уже истинно, поэтому
     * загрузкой считается активное обновление, а полоса гаснет, когда известно число игроков и все они отвечены.
     */
    val showsProgress: Boolean
        get() = isLoading && progress.let { it == null || it.total == 0 || !it.isDone }
}

data class FollowedActivityUiState(
    val owner: FollowedOwner = FollowedOwner.Unknown,
    val tab: FollowedActivityTab = FollowedActivityTab.Scores,
    val scores: FollowedTabState<FollowedScore> = FollowedTabState(),
    val ranking: FollowedTabState<Player> = FollowedTabState(),
)

sealed interface FollowedActivityEvent {
    data class TabSelected(val tab: FollowedActivityTab) : FollowedActivityEvent

    /** Обновить выбранную вкладку: свайп вниз или «Повторить». */
    data object Refresh : FollowedActivityEvent
}
