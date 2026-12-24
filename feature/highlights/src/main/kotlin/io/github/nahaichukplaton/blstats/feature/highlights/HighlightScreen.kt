package io.github.nahaichukplaton.blstats.feature.highlights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.feature.highlights.replay.ReplayWebView
import kotlinx.coroutines.launch
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/** Экран хайлайта: реплей скора на фрагменте превью карты, который запускается сам. */
@Composable
fun HighlightRoute(
    modifier: Modifier = Modifier,
    viewModel: HighlightViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val openFailed = stringResource(R.string.highlight_link_open_failed)
    Box(modifier = modifier.fillMaxSize()) {
        HighlightScreen(
            state = state,
            onEvent = viewModel::onEvent,
            onOpenInBrowser = { url ->
                try {
                    uriHandler.openUri(url)
                } catch (_: IllegalArgumentException) {
                    // На устройстве нет приложения, которое открывает ссылки.
                    snackbarHostState.currentSnackbarData?.dismiss()
                    scope.launch { snackbarHostState.showSnackbar(openFailed) }
                }
            },
        )
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * @param onOpenInBrowser открыть ссылку вне приложения: реплей целиком или ссылку из просмотрщика.
 */
@Composable
fun HighlightScreen(
    state: HighlightUiState,
    onEvent: (HighlightEvent) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (val replay = state.replay) {
        ReplayState.Preparing -> ReplayStatus(modifier = modifier) {
            CircularProgressIndicator()
            StatusNote(text = stringResource(R.string.highlight_replay_preparing))
        }
        is ReplayState.Unavailable -> ReplayStatus(modifier = modifier) {
            StatusNote(text = stringResource(replay.error.replayMessageRes()), isError = true)
            // Карты без архива повтор не вернёт.
            if (replay.error != DataError.NotFound) {
                BlStatsButton(
                    text = stringResource(DsR.string.ds_retry),
                    onClick = { onEvent(HighlightEvent.Retry) },
                    style = BlStatsButtonStyle.Secondary,
                )
            }
        }
        is ReplayState.Open ->
            ReplayContent(replay = replay, onEvent = onEvent, onOpenInBrowser = onOpenInBrowser, modifier = modifier)
    }
}

/** Состояние вместо просмотрщика: поиск точки превью или ошибка. Прокручивается, если экран низкий. */
@Composable
private fun ReplayStatus(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
private fun StatusNote(text: String, isError: Boolean = false, textAlign: TextAlign = TextAlign.Center) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = textAlign,
    )
}

private fun DataError.replayMessageRes(): Int = when (this) {
    DataError.NotFound -> R.string.highlight_replay_no_map
    else -> R.string.highlight_replay_failed
}

/** Просмотрщик реплея на всю высоту экрана и действия под ним. */
@Composable
private fun ReplayContent(
    replay: ReplayState.Open,
    onEvent: (HighlightEvent) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        ReplayWebView(
            highlight = replay.highlight,
            session = replay.session,
            phase = replay.phase,
            onStarted = { onEvent(HighlightEvent.ReplayStarted) },
            onWindowEnded = { onEvent(HighlightEvent.ReplayWindowEnded) },
            onPageReloaded = { onEvent(HighlightEvent.PageReloaded) },
            onOpenExternal = onOpenInBrowser,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StatusNote(text = stringResource(replay.phase.messageRes()), textAlign = TextAlign.Start)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BlStatsButton(
                    text = stringResource(R.string.highlight_replay_repeat),
                    onClick = { onEvent(HighlightEvent.RepeatReplay) },
                    modifier = Modifier.weight(1f),
                    style = BlStatsButtonStyle.Secondary,
                )
                BlStatsButton(
                    text = stringResource(R.string.highlight_replay_watch_full),
                    onClick = { onEvent(HighlightEvent.WatchFullReplay) },
                    modifier = Modifier.weight(1f),
                    // Пока страница грузится, продолжать нечего; после «целиком» кнопка уже сработала.
                    enabled = replay.phase == ReplayPhase.Playing || replay.phase == ReplayPhase.WindowEnded,
                )
            }
            TextButton(
                onClick = { onOpenInBrowser(replay.highlight.url) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.highlight_replay_browser))
            }
        }
    }
}

private fun ReplayPhase.messageRes(): Int = when (this) {
    ReplayPhase.Loading -> R.string.highlight_replay_loading
    ReplayPhase.Playing -> R.string.highlight_replay_playing
    ReplayPhase.WindowEnded -> R.string.highlight_replay_window_ended
    ReplayPhase.Full -> R.string.highlight_replay_full
}
