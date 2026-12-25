package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.PinToggleButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberPinToggleState
import io.github.nahaichukplaton.blstats.core.model.ComparisonResult
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * Экран сравнения двух игроков.
 *
 * Игрока выбирают на отдельном экране, поэтому выбор приходит сюда снаружи.
 *
 * @param initialPair пара из маршрута: из ссылки виджета сравнения или из чужого профиля («Compare with me»);
 * `null` — обычное открытие (модель берёт закреплённую пару, а без неё мой профиль). Сохранённый выбор
 * пользователя важнее и пары из маршрута, и этих значений.
 * @param pickedPlayers игроки, выбранные на экране выбора и ещё не переданные в модель.
 * @param onPickedPlayerConsumed выбор для слота принят, его можно забыть.
 * @param onPickPlayer открыть экран выбора игрока для слота.
 * @param onOpenHighlight открыть хайлайт скора на карте с этим hash.
 * @param onOpenProfile открыть профиль игрока с этим ID.
 */
@Composable
fun CompareRoute(
    initialPair: Pair<String, String>?,
    pickedPlayers: Map<CompareSlot, String>,
    onPickedPlayerConsumed: (CompareSlot) -> Unit,
    onPickPlayer: (CompareSlot) -> Unit,
    onOpenHighlight: (scoreId: Long, mapHash: String) -> Unit,
    onOpenProfile: (playerId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CompareViewModel = hiltViewModel(),
    widgetViewModel: CompareWidgetViewModel = hiltViewModel(),
) {
    val comparison by viewModel.uiState.collectAsStateWithLifecycle()
    val pinRefused by widgetViewModel.pinRefused.collectAsStateWithLifecycle()
    // Систему спрашиваем при возврате на экран (лаунчер могли сменить), а не на каждой рекомпозиции.
    var widgetPinSupported by remember(widgetViewModel) { mutableStateOf(widgetViewModel.isSupported) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { widgetPinSupported = widgetViewModel.isSupported }
    val state = remember(comparison, widgetPinSupported, pinRefused) {
        comparison.copy(widgetPinSupported = widgetPinSupported, widgetPinFailed = pinRefused)
    }

    // Пара из маршрута берётся один раз: ни после поворота, ни после восстановления процесса она не должна
    // затереть выбор пользователя, который хранит модель.
    var pairOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(initialPair) {
        if (initialPair != null && !pairOpened) {
            pairOpened = true
            viewModel.onEvent(CompareEvent.OpenPair(initialPair.first, initialPair.second))
        }
    }

    LaunchedEffect(pickedPlayers) {
        pickedPlayers.forEach { (slot, playerId) ->
            viewModel.onEvent(CompareEvent.PlayerPicked(slot, playerId))
            onPickedPlayerConsumed(slot)
        }
    }

    CompareScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is CompareEvent.PickPlayer -> onPickPlayer(event.slot)
                is CompareEvent.OpenHighlight -> onOpenHighlight(event.scoreId, event.mapHash)
                is CompareEvent.OpenProfile -> onOpenProfile(event.playerId)
                CompareEvent.AddWidget -> widgetViewModel.addWidget()
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

@Composable
fun CompareScreen(
    state: CompareUiState,
    onEvent: (CompareEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val unpinnedMessage = stringResource(R.string.compare_unpinned_message)
    val undoLabel = stringResource(DsR.string.ds_undo)
    val currentPin by rememberUpdatedState(state.pin)
    val currentOnEvent by rememberUpdatedState(onEvent)
    val pinToggleState = rememberPinToggleState()
    val loaded = state.comparison as? ComparisonState.Loaded
    RefreshErrorEffect(error = loaded?.refreshError, snackbarHost = snackbarHost, onEvent = currentOnEvent)
    WidgetRefusedEffect(failed = state.widgetPinFailed, snackbarHost = snackbarHost)
    val refreshIndicatorShown = rememberRefreshIndicatorShown(refreshing = loaded?.refreshing == true)
    val onTogglePin = {
        val wasPinned = currentPin == PinState.Pinned
        currentOnEvent(CompareEvent.TogglePin)
        if (wasPinned) {
            scope.launch {
                snackbarHost.currentSnackbarData?.dismiss()
                val result = snackbarHost.showSnackbar(message = unpinnedMessage, actionLabel = undoLabel)
                if (result == SnackbarResult.ActionPerformed) {
                    // «Отменить» — тоже действие пользователя: булавка играет анимацию.
                    pinToggleState.arm(expectedPinned = true)
                    currentOnEvent(CompareEvent.TogglePin)
                }
            }
        }
    }
    val pairKey = mapEntrancePairKey(state.playerA.idOrEmpty(), state.playerB.idOrEmpty())
    val entrance = rememberSaveable(pairKey, saver = MapEntranceTracker.Saver) { MapEntranceTracker() }
    // После восстановления из сохранённого состояния пара могла смениться: тогда старые позиции не нужны.
    entrance.usePair(pairKey)
    // Сортировка и фильтр считаются один раз на смену данных, а не при каждом чтении `visibleMaps`.
    val visibleMaps = remember(state.comparison, state.sort, state.onlyCommon, state.query) { state.visibleMaps }
    val visibleKeys = remember(visibleMaps) { visibleMaps.map { it.rowKey() } }
    // Применяется до раскладки, где собираются элементы списка: вернувшаяся карта уже забыта и играет появление.
    SideEffect { entrance.retain(visibleKeys) }
    // Пара, текст каждой карточки которой уже показан: переживает уход в профиль и поворот, живёт вне элементов
    // списка. Свой ключ у каждой карточки: нижняя может быть за экраном, когда верхняя уже показана.
    var shownWinsPair by rememberSaveable { mutableStateOf("") }
    var shownStatsPair by rememberSaveable { mutableStateOf("") }
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "slots") {
                Column {
                    if (state.pin != PinState.Unavailable) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            if (state.pin == PinState.Pinned && state.widgetPinSupported) {
                                TextButton(onClick = { onEvent(CompareEvent.AddWidget) }) {
                                    Text(stringResource(R.string.compare_add_widget))
                                }
                            }
                            PinToggleButton(
                                pinned = state.pin == PinState.Pinned,
                                onToggle = onTogglePin,
                                state = pinToggleState,
                                pinLabel = stringResource(R.string.compare_pin),
                                unpinLabel = stringResource(R.string.compare_unpin),
                            )
                        }
                    }
                    PlayerSlots(
                        playerA = state.playerA,
                        playerB = state.playerB,
                        showProfileButtons = state.comparison is ComparisonState.Loaded,
                        onEvent = onEvent,
                    )
                }
            }
            when (val comparison = state.comparison) {
                ComparisonState.Idle -> item(key = "idle") {
                    EmptyState(
                        title = stringResource(R.string.compare_idle_title),
                        description = stringResource(R.string.compare_idle_description),
                    )
                }
                ComparisonState.SamePlayer -> item(key = "same") {
                    EmptyState(
                        title = stringResource(R.string.compare_same_title),
                        description = stringResource(R.string.compare_same_description),
                    )
                }
                ComparisonState.Loading -> item(key = "loading") { LoadingBlock() }
                is ComparisonState.Failed -> item(key = "error") {
                    ErrorState(error = comparison.error, onRetry = { onEvent(CompareEvent.Retry) })
                }
                is ComparisonState.Loaded -> loadedItems(
                    state = state,
                    maps = visibleMaps,
                    result = comparison.result,
                    entrance = entrance,
                    shownWinsPair = shownWinsPair,
                    onWinsShown = { shownWinsPair = it },
                    shownStatsPair = shownStatsPair,
                    onStatsShown = { shownStatsPair = it },
                    onEvent = onEvent,
                )
            }
        }
        if (refreshIndicatorShown) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .testTag(CompareRefreshIndicatorTag),
            )
        }
        SnackbarHost(hostState = snackbarHost, modifier = Modifier.align(Alignment.BottomCenter))
    }
    val openedMap = state.openedMap
    val result = (state.comparison as? ComparisonState.Loaded)?.result
    if (openedMap != null && result != null) {
        CompareStatsSheet(
            map = openedMap,
            nameA = result.playerA.name,
            nameB = result.playerB.name,
            onDismiss = { currentOnEvent(CompareEvent.CloseMapStats) },
        )
    }
}

@Suppress("LongParameterList")
private fun LazyListScope.loadedItems(
    state: CompareUiState,
    maps: List<MapComparison>,
    result: ComparisonResult,
    entrance: MapEntranceTracker,
    shownWinsPair: String,
    onWinsShown: (String) -> Unit,
    shownStatsPair: String,
    onStatsShown: (String) -> Unit,
    onEvent: (CompareEvent) -> Unit,
) {
    // Ключ с порядком игроков: перестановка (A↔B) меняет его и заново проигрывает текст карточек. Сохранённый
    // «показанный» ключ тоже с порядком, поэтому прокрутка, возврат из профиля и восстановление в той же
    // ориентации не повторяют показ, а Loaded(1,2) → Loading → Loaded(2,1) считается перестановкой.
    val statsKey = "${result.playerA.id}>${result.playerB.id}"
    item(key = "wins") {
        val statEntrance = rememberStatEntrance(statsKey, shownWinsPair, onWinsShown)
        WinsCard(result = result, modifier = Modifier.testTag(CompareWinsCardTag), entrance = statEntrance)
    }
    item(key = "stats") {
        val statEntrance = rememberStatEntrance(statsKey, shownStatsPair, onStatsShown)
        StatsCard(
            playerA = result.playerA,
            playerB = result.playerB,
            modifier = Modifier.testTag(CompareStatsCardTag),
            entrance = statEntrance,
        )
    }
    item(key = "controls") {
        MapControls(sort = state.sort, onlyCommon = state.onlyCommon, query = state.query, onEvent = onEvent)
    }
    if (maps.isEmpty()) {
        item(key = "no-maps") {
            NoMapsState(
                reason = noMapsReason(
                    query = state.query,
                    onlyCommon = state.onlyCommon,
                    anyMaps = result.maps.isNotEmpty(),
                ),
            )
        }
    } else {
        itemsIndexed(
            items = maps,
            key = { _, map -> map.rowKey() },
            contentType = { _, _ -> "map" },
        ) { index, map ->
            MapEntrance(rowKey = map.rowKey(), index = index, tracker = entrance) {
                MapRow(
                    map = map,
                    nameA = result.playerA.name,
                    nameB = result.playerB.name,
                    highlightOptions = map.highlightOptions(nameA = result.playerA.name, nameB = result.playerB.name),
                    onCompareStats = { onEvent(CompareEvent.OpenMapStats(map.key)) },
                    onOpenHighlight = { onEvent(CompareEvent.OpenHighlight(it.id, it.map.hash)) },
                )
            }
        }
    }
}

/** Пустая таблица карт: что сказать игроку по причине [reason]. */
@Composable
private fun NoMapsState(reason: NoMapsReason) {
    when (reason) {
        NoMapsReason.NoCommon -> EmptyState(
            title = stringResource(R.string.compare_no_maps_title),
            description = stringResource(R.string.compare_no_maps_description),
        )
        NoMapsReason.NoMaps -> EmptyState(
            title = stringResource(R.string.compare_no_maps_title),
            description = stringResource(R.string.compare_no_maps_at_all_description),
        )
        NoMapsReason.NoMatch -> EmptyState(
            title = stringResource(R.string.compare_search_empty_title),
            description = stringResource(R.string.compare_search_empty_description),
        )
        NoMapsReason.NoMatchOnlyCommon -> EmptyState(
            title = stringResource(R.string.compare_search_empty_title),
            description = stringResource(R.string.compare_search_empty_description) + " " +
                stringResource(R.string.compare_search_empty_only_common),
        )
    }
}

@Composable
private fun LoadingBlock() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(
            text = stringResource(R.string.compare_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun SlotState.idOrEmpty(): String = (this as? SlotState.Selected)?.playerId.orEmpty()

/**
 * Показывает отказ лаунчера поставить виджет, когда он случился при открытом экране (запрос идёт после «Done» в
 * настройке виджета). Отказ, который был до открытия экрана, не показывается: он уже не про это нажатие.
 */
@Composable
private fun WidgetRefusedEffect(failed: Boolean, snackbarHost: SnackbarHostState) {
    var seen by remember { mutableStateOf(failed) }
    val message = stringResource(R.string.compare_widget_failed)
    LaunchedEffect(failed) {
        if (failed && !seen) {
            snackbarHost.currentSnackbarData?.dismiss()
            snackbarHost.showSnackbar(message)
        }
        seen = failed
    }
}

/** Короткое сообщение с «Повторить», когда фоновое обновление не удалось, а кэш остался на экране. */
@Composable
private fun RefreshErrorEffect(error: DataError?, snackbarHost: SnackbarHostState, onEvent: (CompareEvent) -> Unit) {
    val scope = rememberCoroutineScope()
    val message = stringResource(R.string.compare_refresh_failed)
    val retryLabel = stringResource(DsR.string.ds_retry)
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(error) {
        if (error != null) {
            currentOnEvent(CompareEvent.RefreshErrorShown)
            // Запускаем в своей области: сброс ошибки меняет ключ эффекта и отменил бы показ сообщения.
            scope.launch {
                snackbarHost.currentSnackbarData?.dismiss()
                val result = snackbarHost.showSnackbar(message = message, actionLabel = retryLabel)
                if (result == SnackbarResult.ActionPerformed) currentOnEvent(CompareEvent.Retry)
            }
        }
    }
}

/**
 * Индикатор появляется не сразу: когда всё свежо, обновление кончается за миллисекунды и он только мигал бы.
 */
@Composable
private fun rememberRefreshIndicatorShown(refreshing: Boolean): Boolean {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing) {
        shown = false
        if (refreshing) {
            delay(RefreshIndicatorDelayMillis)
            shown = true
        }
    }
    return shown
}

/** Через сколько фоновое обновление поверх кэша показывает индикатор. */
internal const val RefreshIndicatorDelayMillis = 400L

internal const val CompareRefreshIndicatorTag = "compare_refresh_indicator"
