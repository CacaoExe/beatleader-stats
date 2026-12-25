package io.github.nahaichukplaton.blstats.feature.compare

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.ListPreferencesRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.SortScope
import io.github.nahaichukplaton.blstats.core.data.widget.ComparisonCacheListener
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.LeaderboardKey
import io.github.nahaichukplaton.blstats.feature.compare.domain.ComparePlayersUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Ключи `SavedStateHandle`: аргументы маршрута и выбранные игроки. Имена аргументов — это поля `CompareDestination`
 * из `:app`; за совпадением следит `CompareLinkNavigationTest`.
 */
private const val KEY_ROUTE_A = "playerA"
private const val KEY_ROUTE_B = "playerB"
private const val KEY_SELECTED_A = "selected_player_a"
private const val KEY_SELECTED_B = "selected_player_b"

@Suppress("LongParameterList") // Зависимости от Hilt: общего объекта для них нет.
@HiltViewModel
class CompareViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val playerRepository: PlayerRepository,
    myProfileRepository: MyProfileRepository,
    private val pinnedComparisonRepository: PinnedComparisonRepository,
    private val comparePlayers: ComparePlayersUseCase,
    private val listPreferences: ListPreferencesRepository,
    comparisonCache: ComparisonCacheListener,
) : ViewModel() {
    private data class Options(
        val sort: MapSort = MapSort.AccuracyDiff,
        val onlyCommon: Boolean = true,
        val query: String = "",
        val openedMap: LeaderboardKey? = null,
    )

    /**
     * Временное сравнение: пара задана маршрутом. Берётся из аргументов, а не из [CompareEvent.OpenPair]: после
     * смерти процесса событие не повторяется. Сортировка и фильтр такого экрана не сохраняются.
     */
    private val temporary = savedStateHandle.get<String>(KEY_ROUTE_A) != null &&
        savedStateHandle.get<String>(KEY_ROUTE_B) != null
    private val savedSelection = SavedSelection(savedStateHandle)
    private val selection = savedSelection.selection
    private val comparison = MutableStateFlow<ComparisonState>(ComparisonState.Idle)
    private val runner = ComparisonRunner(viewModelScope, comparison, comparePlayers, comparisonCache)
    private val options = MutableStateFlow(Options())
    private var compareJob: Job? = null
    private var sortTouched = false
    private var onlyCommonTouched = false

    /** Был ли текущий запуск ручным «Повторить»: перезапуск после смены мест не должен брать кэш. */
    private var compareForce = false

    @OptIn(ExperimentalCoroutinesApi::class)
    private val slots: Flow<Pair<SlotState, SlotState>> = selection.flatMapLatest { selected ->
        combine(slot(selected.a), slot(selected.b), ::Pair)
    }

    val uiState: StateFlow<CompareUiState> =
        combine(
            slots,
            comparison,
            options,
            selection,
            pinnedComparisonRepository.pinned,
        ) { slots, comparison, options, selection, pinned ->
            CompareUiState(
                playerA = slots.first,
                playerB = slots.second,
                comparison = comparison,
                sort = options.sort,
                onlyCommon = options.onlyCommon,
                query = options.query,
                openedMapKey = options.openedMap,
                pin = pinState(selection.a, selection.b, pinned),
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CompareUiState(),
        )

    init {
        viewModelScope.launch {
            val savedName = listPreferences.sortName(SortScope.CompareMaps).first()
            val savedOnlyCommon = listPreferences.compareOnlyCommon.first()
            val defaults = Options()
            // Применяем сохранённое только к тому полю, которое пользователь ещё не менял.
            val sort = MapSort.entries.firstOrNull { it.name == savedName } ?: defaults.sort
            options.update {
                it.copy(
                    sort = if (sortTouched) it.sort else sort,
                    onlyCommon = if (onlyCommonTouched) it.onlyCommon else savedOnlyCommon ?: defaults.onlyCommon,
                )
            }
        }
        // Восстанавливаем сразу, а не в корутине: игрок с экрана выбора может прийти раньше неё.
        val (restoredA, restoredB) = selection.value
        if (restoredA != null || restoredB != null) {
            // Пустой слот тоже выбор пользователя (например, после смены мест): мой профиль его не занимает.
            if (!compare()) listOfNotNull(restoredA, restoredB).distinct().forEach(::loadProfile)
        } else {
            viewModelScope.launch {
                val pinned = pinnedComparisonRepository.pinned.first()
                if (pinned != null) {
                    // Закреплённая пара важнее закреплённого профиля: она занимает оба слота,
                    // но не затирает выбор, который пришёл, пока читалось хранилище.
                    if (selection.value == Selection()) pickPair(pinned.playerAId, pinned.playerBId)
                } else {
                    // Закреплённый «мой профиль» подставляется в первый слот, если его ещё не заняли.
                    val myPlayerId = myProfileRepository.myPlayerId.first()
                    if (myPlayerId != null && selection.value.a == null) pick(CompareSlot.A, myPlayerId)
                }
            }
        }
    }

    fun onEvent(event: CompareEvent) {
        when (event) {
            is CompareEvent.PlayerPicked -> pick(event.slot, event.playerId)
            CompareEvent.SwapPlayers -> swap()
            is CompareEvent.OpenPair -> pickPair(event.playerAId, event.playerBId)
            CompareEvent.Retry -> compare(force = true)
            CompareEvent.RefreshErrorShown -> comparison.update {
                (it as? ComparisonState.Loaded)?.copy(refreshError = null) ?: it
            }
            CompareEvent.TogglePin -> togglePin()
            is CompareEvent.SortSelected -> selectSort(event.sort)
            is CompareEvent.OnlyCommonChanged -> selectOnlyCommon(event.onlyCommon)
            is CompareEvent.QueryChanged -> options.update { it.copy(query = event.query) }
            is CompareEvent.OpenMapStats -> options.update { it.copy(openedMap = event.key) }
            CompareEvent.CloseMapStats -> options.update { it.copy(openedMap = null) }
            CompareEvent.AddWidget,
            is CompareEvent.PickPlayer,
            is CompareEvent.OpenHighlight,
            is CompareEvent.OpenProfile,
            -> Unit
        }
    }

    private fun selectSort(sort: MapSort) {
        sortTouched = true
        options.update { it.copy(sort = sort) }
        if (temporary) return
        viewModelScope.launch {
            withContext(NonCancellable) { listPreferences.setSortName(SortScope.CompareMaps, sort.name) }
        }
    }

    private fun selectOnlyCommon(onlyCommon: Boolean) {
        onlyCommonTouched = true
        options.update { it.copy(onlyCommon = onlyCommon) }
        if (temporary) return
        viewModelScope.launch {
            withContext(NonCancellable) { listPreferences.setCompareOnlyCommon(onlyCommon) }
        }
    }

    private fun slot(playerId: String?): Flow<SlotState> =
        if (playerId == null) {
            flowOf(SlotState.Empty)
        } else {
            playerRepository.observePlayer(playerId).map { SlotState.Selected(playerId, it) }
        }

    private fun pick(slot: CompareSlot, playerId: String) {
        savedSelection.update {
            when (slot) {
                CompareSlot.A -> it.copy(a = playerId)
                CompareSlot.B -> it.copy(b = playerId)
            }
        }
        if (!compare()) loadProfile(playerId)
    }

    /** Занимает оба слота и запускает одно сравнение, а не по одному на каждый слот. */
    private fun pickPair(playerAId: String, playerBId: String) {
        savedSelection.update { Selection(a = playerAId, b = playerBId) }
        if (!compare()) {
            loadProfile(playerAId)
            loadProfile(playerBId)
        }
    }

    // Результаты поиска в базу не попадают, поэтому профиль для слота догружается здесь.
    // Когда сравнение стартует, профили обновляет оно само, и второй запрос не нужен.
    private fun loadProfile(playerId: String) {
        viewModelScope.launch {
            if (playerRepository.observePlayer(playerId).first() == null) playerRepository.refreshPlayer(playerId)
        }
    }

    private fun togglePin() {
        val (a, b) = selection.value
        viewModelScope.launch {
            val pinned = pinnedComparisonRepository.pinned.first()
            when (pinState(a, b, pinned)) {
                PinState.Pinned -> pinnedComparisonRepository.unpin()
                PinState.CanPin -> pinnedComparisonRepository.pin(checkNotNull(a), checkNotNull(b))
                PinState.Unavailable -> Unit
            }
        }
    }

    private fun swap() {
        savedSelection.update { Selection(a = it.b, b = it.a) }
        val loaded = comparison.value as? ComparisonState.Loaded
        if (loaded != null) {
            comparison.value = loaded.copy(result = loaded.result.swapped())
            // Фоновое обновление шло со старым порядком игроков: перезапускаем его с новым.
            val (a, b) = selection.value
            if (loaded.refreshing && a != null && b != null) {
                compareJob?.cancel()
                compareJob = runner.launch(a, b, force = compareForce, cacheFirst = false)
            }
        } else {
            compare(force = compareForce)
        }
    }

    /**
     * @param force игнорировать свежесть кэша (ручное «повторить»).
     * @return `true`, если сравнение запущено (и профили игроков загрузит оно).
     */
    private fun compare(force: Boolean = false): Boolean {
        compareJob?.cancel()
        compareForce = force
        val (a, b) = selection.value
        return when {
            a == null || b == null -> {
                options.update { it.copy(openedMap = null) }
                comparison.value = ComparisonState.Idle
                false
            }
            a == b -> {
                options.update { it.copy(openedMap = null) }
                comparison.value = ComparisonState.SamePlayer
                false
            }
            else -> {
                val shown = comparison.value as? ComparisonState.Loaded
                if (shown != null && shown.result.playerA.id == a && shown.result.playerB.id == b) {
                    // Та же пара уже на экране: обновляем поверх неё, не сбрасывая таблицу и открытое окно карты.
                    // Если после обновления такой карты в результате нет, uiState.openedMap даст закрытое окно.
                    comparison.value = shown.copy(refreshing = true, refreshError = null)
                    compareJob = runner.launch(a, b, force, cacheFirst = false)
                } else {
                    // Пара сменилась: окно со старой картой не должно открыться снова.
                    options.update { it.copy(openedMap = null) }
                    // Из «ничего не выбрано» не показываем заглушку: кэш читается за миллисекунды.
                    if (comparison.value != ComparisonState.Idle) comparison.value = ComparisonState.Loading
                    compareJob = runner.launch(a, b, force, cacheFirst = true)
                }
                true
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

private data class Selection(val a: String? = null, val b: String? = null)

/** Выбор игроков, который переживает смерть процесса: каждое изменение сразу попадает в [handle]. */
private class SavedSelection(private val handle: SavedStateHandle) {
    private val current = MutableStateFlow(Selection(a = handle[KEY_SELECTED_A], b = handle[KEY_SELECTED_B]))
    val selection: StateFlow<Selection> = current.asStateFlow()

    fun update(change: (Selection) -> Selection) {
        val changed = change(current.value)
        handle[KEY_SELECTED_A] = changed.a
        handle[KEY_SELECTED_B] = changed.b
        current.value = changed
    }
}

/** Запускает сравнение и ведёт [comparison] от кэша к свежему результату. */
private class ComparisonRunner(
    private val scope: CoroutineScope,
    private val comparison: MutableStateFlow<ComparisonState>,
    private val comparePlayers: ComparePlayersUseCase,
    private val comparisonCache: ComparisonCacheListener,
) {
    /**
     * Показывает кэш (если он полный), затем обновляет данные. Результат заменяет кэшированный без промежуточного
     * `Loading`: иначе строки карт теряют «показанность» и заново проигрывают появление.
     */
    fun launch(a: String, b: String, force: Boolean, cacheFirst: Boolean): Job = scope.launch {
        if (cacheFirst) {
            val cached = comparePlayers.cached(a, b)
            comparison.value = if (cached != null) {
                ComparisonState.Loaded(cached, refreshing = true)
            } else {
                ComparisonState.Loading
            }
        }
        comparison.value = when (val result = comparePlayers(a, b, force = force)) {
            is DataResult.Success -> {
                // Кэш пары изменился: виджет сравнения перечитает счёт и скоры.
                comparisonCache.onComparisonCached(a, b)
                ComparisonState.Loaded(result.data)
            }
            is DataResult.Failure -> {
                // Кэш остаётся на экране: полноэкранная ошибка только когда показывать нечего.
                val shown = comparison.value as? ComparisonState.Loaded
                shown?.copy(refreshing = false, refreshError = result.error) ?: ComparisonState.Failed(result.error)
            }
        }
    }
}
