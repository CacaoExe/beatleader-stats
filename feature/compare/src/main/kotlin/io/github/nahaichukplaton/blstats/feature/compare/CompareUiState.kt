package io.github.nahaichukplaton.blstats.feature.compare

import io.github.nahaichukplaton.blstats.core.model.ComparisonResult
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.Player

/** Сторона сравнения, в которую выбирают игрока. */
enum class CompareSlot { A, B }

/**
 * Состояние экрана сравнения.
 *
 * @property onlyCommon показывать в таблице только карты, которые играли оба.
 * @property query поиск по картам сравнения; пустая строка — без поиска.
 * @property pin можно ли закрепить текущую пару и закреплена ли она.
 * @property openedMapKey карта, открытая в окне сравнения уровня; `null` — окно закрыто.
 */
data class CompareUiState(
    val playerA: SlotState = SlotState.Empty,
    val playerB: SlotState = SlotState.Empty,
    val comparison: ComparisonState = ComparisonState.Idle,
    val sort: MapSort = MapSort.AccuracyDiff,
    val onlyCommon: Boolean = true,
    val query: String = "",
    val pin: PinState = PinState.Unavailable,
    val widgetPinSupported: Boolean = false,
    val widgetPinFailed: Boolean = false,
    val openedMapKey: LeaderboardKey? = null,
) {
    /**
     * Карта в открытом окне. Ищется среди всех карт сравнения, а не среди видимых: поиск и фильтр окно не закрывают.
     * После смены игроков местами это уже карта с переставленными сторонами. `null`, если окно закрыто или
     * сравнение не загружено.
     */
    val openedMap: MapComparison?
        get() = openedMapKey?.let { key ->
            (comparison as? ComparisonState.Loaded)?.result?.maps?.firstOrNull { it.key == key }
        }

    /** Строки таблицы карт с учётом сортировки и фильтра; пусто, пока сравнение не загружено. */
    val visibleMaps: List<MapComparison>
        get() = (comparison as? ComparisonState.Loaded)
            ?.let { sortedMaps(it.result.maps, sort, onlyCommon, query) }
            .orEmpty()
}

sealed interface SlotState {
    data object Empty : SlotState

    /** @property player профиль из кэша; `null`, пока он не загрузился. */
    data class Selected(val playerId: String, val player: Player?) : SlotState
}

sealed interface ComparisonState {
    /** Выбраны не оба игрока. */
    data object Idle : ComparisonState

    /** В обоих слотах один и тот же игрок: сравнивать нечего. */
    data object SamePlayer : ComparisonState

    data object Loading : ComparisonState

    /**
     * Результат сравнения.
     *
     * @property refreshing поверх результата из кэша идёт фоновое обновление.
     * @property refreshError фоновое обновление не удалось; результат остаётся прежним. Экран показывает
     * короткое сообщение и сообщает [CompareEvent.RefreshErrorShown].
     */
    data class Loaded(
        val result: ComparisonResult,
        val refreshing: Boolean = false,
        val refreshError: DataError? = null,
    ) : ComparisonState

    data class Failed(val error: DataError) : ComparisonState
}

sealed interface CompareEvent {
    /** Игрок выбран на экране выбора. */
    data class PlayerPicked(val slot: CompareSlot, val playerId: String) : CompareEvent

    data object SwapPlayers : CompareEvent

    /** Открыть пару из маршрута (виджет сравнения или чужой профиль): занимает оба слота и запускает сравнение. */
    data class OpenPair(val playerAId: String, val playerBId: String) : CompareEvent

    /** Повторить сравнение после ошибки; данные запрашиваются заново, даже если они свежие. */
    data object Retry : CompareEvent

    /** Сообщение об ошибке фонового обновления показано. */
    data object RefreshErrorShown : CompareEvent

    /** Закрепить текущую пару или снять закрепление. */
    data object TogglePin : CompareEvent

    /** Поставить виджет сравнения для закреплённой пары: открывает его настройку. */
    data object AddWidget : CompareEvent

    data class SortSelected(val sort: MapSort) : CompareEvent

    data class OnlyCommonChanged(val onlyCommon: Boolean) : CompareEvent

    /** Изменён текст поиска по картам. */
    data class QueryChanged(val query: String) : CompareEvent

    /** Нажат слот игрока; обрабатывается навигацией, а не ViewModel. */
    data class PickPlayer(val slot: CompareSlot) : CompareEvent

    /** Нажата кнопка «Сравнить» на карточке карты с ключом [key]: открыть окно сравнения уровня. */
    data class OpenMapStats(val key: LeaderboardKey) : CompareEvent

    /** Окно сравнения уровня закрыто (свайпом вниз или кнопкой «назад»). */
    data object CloseMapStats : CompareEvent

    /** Нажата «Открыть профиль» под слотом игрока [playerId]; обрабатывается навигацией. */
    data class OpenProfile(val playerId: String) : CompareEvent

    /** В строке карты выбран хайлайт скора [scoreId] на карте [mapHash]; обрабатывается навигацией. */
    data class OpenHighlight(val scoreId: Long, val mapHash: String) : CompareEvent
}
