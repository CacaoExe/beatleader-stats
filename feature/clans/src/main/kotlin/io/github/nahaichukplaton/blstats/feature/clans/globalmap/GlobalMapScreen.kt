package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.ClanTag
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox
import io.github.nahaichukplaton.blstats.core.designsystem.format.parseHexColor
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.core.model.GlobalMapClan
import io.github.nahaichukplaton.blstats.core.model.GlobalMapClanPp
import io.github.nahaichukplaton.blstats.core.model.GlobalMapPoint
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.mapsText

/**
 * Высота при обычном шрифте, в которую на узком экране помещаются все подсказки и кнопка: без строки про ничьи и с ней.
 * С размером шрифта растёт.
 */
private val AllHintsMinHeight = 128.dp
private val AllHintsMinHeightWithTies = 160.dp

/** Тег холста карты для тестов. */
internal const val CaptureMapTag = "capture-map"

/**
 * Карта захватов.
 *
 * @param onOpenMapLeaderboard открыть лидерборд карты с этим ID.
 * @param onOpenClan открыть экран клана с этим тегом.
 */
@Composable
fun GlobalMapRoute(
    onOpenMapLeaderboard: (leaderboardId: String) -> Unit,
    onOpenClan: (tag: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GlobalMapViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    GlobalMapScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                // Нажатие приходит с задержкой: холст ждёт, не двойное ли оно. За это время экран могли закрыть или
                // открыть с него другой, и лидерборд лёг бы поверх чужого экрана.
                is GlobalMapEvent.OpenMap -> if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    onOpenMapLeaderboard(event.leaderboardId)
                }
                is GlobalMapEvent.OpenClan -> onOpenClan(event.tag)
                GlobalMapEvent.Retry -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

@Composable
fun GlobalMapScreen(state: GlobalMapUiState, onEvent: (GlobalMapEvent) -> Unit, modifier: Modifier = Modifier) {
    when (state) {
        GlobalMapUiState.Loading -> {
            val description = stringResource(R.string.global_map_loading)
            ShimmerBox(
                modifier = modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .clearAndSetSemantics { contentDescription = description },
            )
        }
        GlobalMapUiState.Empty -> EmptyState(
            title = stringResource(R.string.global_map_empty_title),
            modifier = modifier,
            description = stringResource(R.string.global_map_empty_description),
        )
        is GlobalMapUiState.Failed -> ErrorState(
            error = state.error,
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            onRetry = { onEvent(GlobalMapEvent.Retry) },
        )
        is GlobalMapUiState.Loaded -> LoadedMap(state.layout, onEvent, modifier)
    }
}

/**
 * Карта, а под ней (в альбомной ориентации сбоку, иначе обоим не хватит высоты) кнопка списка кланов. Список
 * открывается рядом с картой, а не поверх: по точкам TalkBack не ходит, и список — единственный путь к кланам без
 * прицеливания.
 */
@Composable
private fun LoadedMap(layout: GlobalMapLayout, onEvent: (GlobalMapEvent) -> Unit, modifier: Modifier = Modifier) {
    // Состояния живут выше развилки: при смене ориентации ни вид карты, ни открытый список не теряются.
    val camera = rememberMapCamera()
    var showClans by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val description = mapDescription(layout)
    val map = @Composable { mapModifier: Modifier ->
        CaptureMap(
            layout = layout,
            cameraState = camera,
            onOpenMap = { onEvent(GlobalMapEvent.OpenMap(it)) },
            modifier = mapModifier
                .testTag(CaptureMapTag)
                .semantics { contentDescription = description },
        )
    }
    val controls = @Composable { controlsModifier: Modifier, showsDotsHint: Boolean ->
        MapControls(
            layout = layout,
            showsDotsHint = showsDotsHint,
            listState = listState,
            showClans = showClans,
            onToggleClans = {
                showClans = !showClans
                // Кнопка встаёт вверх списка: на низком экране с крупным шрифтом строки иначе открылись бы за краем.
                if (showClans) listState.requestScrollToItem(index = if (layout.hasTies) 2 else 1)
            },
            onEvent = onEvent,
            modifier = controlsModifier,
        )
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        val controlsHeight = if (isLandscape) maxHeight else maxHeight / 2
        // Не помещается всё — уступает первая подсказка: без кнопки, ушедшей за край, хуже.
        val hintsHeight = if (layout.hasTies) AllHintsMinHeightWithTies else AllHintsMinHeight
        val showsDotsHint = controlsHeight >= hintsHeight * LocalDensity.current.fontScale
        if (isLandscape) {
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                map(Modifier.fillMaxHeight().weight(1f))
                controls(Modifier.weight(1f), showsDotsHint)
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                map(Modifier.fillMaxWidth().weight(1f))
                controls(Modifier.fillMaxWidth().heightIn(max = controlsHeight), showsDotsHint)
            }
        }
    }
}

/**
 * Подсказки, кнопка списка и строки кланов, если он открыт. Всё в одном прокручиваемом списке: на низком экране с
 * крупным шрифтом подсказки и кнопка занимают всю высоту, и отдельному списку места бы не осталось.
 */
@Composable
private fun MapControls(
    layout: GlobalMapLayout,
    showsDotsHint: Boolean,
    listState: LazyListState,
    showClans: Boolean,
    onToggleClans: () -> Unit,
    onEvent: (GlobalMapEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "hint", contentType = "hint") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showsDotsHint) Hint(text = stringResource(R.string.global_map_dots))
                Hint(text = stringResource(R.string.global_map_hint))
            }
        }
        if (layout.hasTies) {
            item(key = "ties", contentType = "hint") { Hint(text = stringResource(R.string.global_map_ties)) }
        }
        if (layout.clans.isNotEmpty()) {
            item(key = "toggle", contentType = "toggle") {
                BlStatsButton(
                    text = stringResource(
                        if (showClans) R.string.global_map_hide_clans else R.string.global_map_show_clans,
                    ),
                    onClick = onToggleClans,
                    modifier = Modifier.fillMaxWidth(),
                    style = BlStatsButtonStyle.Secondary,
                )
            }
        }
        if (showClans) {
            items(items = layout.clans, key = { it.clan.id }, contentType = { "clan" }) { captures ->
                ClanRow(captures, onClick = { onEvent(GlobalMapEvent.OpenClan(captures.clan.tag)) })
            }
        }
    }
}

@Composable
private fun mapDescription(layout: GlobalMapLayout): String {
    val total = mapsText(layout.mapsCount)
    val largest = layout.clans.firstOrNull { it.mapsCount > 0 }
        ?: return stringResource(R.string.global_map_description_no_clans, total)
    return stringResource(R.string.global_map_description, total, largest.clan.tag, mapsText(largest.mapsCount))
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClanRow(captures: ClanCaptures, onClick: () -> Unit) {
    BlStatsCard(onClick = onClick, glow = true) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ClanTag(tag = captures.clan.tag, color = parseHexColor(captures.clan.color))
            Text(
                text = mapsText(captures.mapsCount),
                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = false,
            )
        }
    }
}

@Preview(widthDp = 360, heightDp = 700)
@Composable
private fun GlobalMapScreenPreview() {
    val clans = listOf(
        GlobalMapClan(id = 1, tag = "UKR", color = "#ffdd00", x = 100.0, y = 50.0),
        GlobalMapClan(id = 2, tag = "CATT", color = "#0400ff", x = 0.0, y = 0.0),
        GlobalMapClan(id = 3, tag = "LUCK", color = "#47ffaf", x = -100.0, y = -20.0),
    )
    val points = List(600) { i ->
        GlobalMapPoint(
            leaderboardId = "$i",
            coverUrl = null,
            stars = 2.0 + i % 12,
            isTie = i % 50 == 0,
            clans = listOf(GlobalMapClanPp(clanId = if (i % 7 == 0) 2 else 1 + i % 3, pp = 1.0 * i)),
        )
    }
    val layout = remember { layOutGlobalMap(GlobalMap(points, clans)) }
    BlStatsTheme {
        BlStatsBackground { GlobalMapScreen(state = GlobalMapUiState.Loaded(layout), onEvent = {}) }
    }
}
