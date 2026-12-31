package io.github.nahaichukplaton.blstats.home

/** События экрана «Главная». */
sealed interface HomeEvent {
    data object OpenLeaderboard : HomeEvent

    data object OpenFollows : HomeEvent

    data object OpenCompare : HomeEvent

    data object OpenFollowedActivity : HomeEvent

    data object OpenMaps : HomeEvent

    data object OpenClans : HomeEvent

    /** Кнопка карточки «Find your profile». */
    data object FindPlayer : HomeEvent
}
