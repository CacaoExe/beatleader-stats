package io.github.nahaichukplaton.blstats.feature.profile

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.PlayerAwards
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint

/**
 * Состояние экрана профиля.
 *
 * @property player профиль из кэша; `null`, пока он ни разу не загружен.
 * @property history история ранга от старых точек к новым.
 * @property isRefreshing идёт обновление из сети.
 * @property error ошибка последнего обновления; `null`, если оно прошло успешно или ещё идёт.
 * @property historyExpanded раскрыта ли карточка истории; выбор один на все профили и переживает перезапуск.
 * @property isMyProfile этот игрок закреплён как «мой профиль».
 * @property compareWithId мой закреплённый игрок, если это не он; `null` — сравнивать не с кем.
 * @property awards значки и достижения из кэша; их обновление не показывает ошибок.
 */
data class ProfileUiState(
    val playerId: String,
    val player: Player? = null,
    val history: List<RankHistoryPoint> = emptyList(),
    val isRefreshing: Boolean = false,
    val error: DataError? = null,
    val chartMode: ChartMode = ChartMode.Rank,
    val historyExpanded: Boolean = false,
    val isMyProfile: Boolean = false,
    val compareWithId: String? = null,
    val awards: PlayerAwards = PlayerAwards(),
) {
    /** Что показывать на экране. */
    val kind: ProfileScreenKind
        get() = when {
            player != null -> ProfileScreenKind.Content
            isRefreshing || error == null -> ProfileScreenKind.Loading
            error == DataError.NotFound -> ProfileScreenKind.NotFound
            else -> ProfileScreenKind.Error
        }

    /** Карточка значков и достижений видна, только если есть хоть что-то одно. */
    val showsAwards: Boolean get() = awards.badges.isNotEmpty() || awards.achievements.isNotEmpty()

    /** Обновить не удалось, на экране данные из кэша. */
    val showsCachedData: Boolean get() = player != null && error != null
}

enum class ProfileScreenKind { Loading, Content, Error, NotFound }

enum class ChartMode { Rank, Pp }

sealed interface ProfileEvent {
    /** Pull-to-refresh или кнопка «Повторить». */
    data object Refresh : ProfileEvent

    data class ChartModeSelected(val mode: ChartMode) : ProfileEvent

    data class HistoryExpandedChanged(val expanded: Boolean) : ProfileEvent

    /** Закрепить этого игрока как «мой профиль» или открепить, если он уже закреплён. */
    data object ToggleMyProfile : ProfileEvent

    /** Нажат тег клана в шапке; обрабатывается навигацией, ViewModel его не видит. */
    data class OpenClan(val tag: String) : ProfileEvent

    /** Сравнить этого игрока с моим закреплённым [myPlayerId]; тоже обрабатывается навигацией. */
    data class CompareWithMe(val myPlayerId: String) : ProfileEvent
}
