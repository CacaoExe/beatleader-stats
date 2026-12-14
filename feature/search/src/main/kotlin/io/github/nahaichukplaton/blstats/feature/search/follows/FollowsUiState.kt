package io.github.nahaichukplaton.blstats.feature.search.follows

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer

/** Вкладка экрана: на кого подписан закреплённый игрок и кто подписан на него. */
enum class FollowsTab { Following, Followers }

/** Состояние одного списка. */
sealed interface FollowsList {
    /** Профиль не закреплён, спросить не у кого. */
    data object NoProfile : FollowsList

    data object Loading : FollowsList

    data class Loaded(val players: List<FollowedPlayer>) : FollowsList

    data class Failed(val error: DataError) : FollowsList
}

data class FollowsUiState(
    val tab: FollowsTab = FollowsTab.Following,
    val following: FollowsList = FollowsList.Loading,
    val followers: FollowsList = FollowsList.Loading,
) {
    /** Список выбранной вкладки. */
    val visible: FollowsList
        get() = when (tab) {
            FollowsTab.Following -> following
            FollowsTab.Followers -> followers
        }
}

sealed interface FollowsEvent {
    data class TabSelected(val tab: FollowsTab) : FollowsEvent

    data object Retry : FollowsEvent
}
