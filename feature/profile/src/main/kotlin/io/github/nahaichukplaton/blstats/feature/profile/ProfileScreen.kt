package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.LocalPinToggleState
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberPinToggleState
import kotlinx.coroutines.launch
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * Экран профиля с подключённой ViewModel.
 *
 * @param onOpenClan открыть клан с этим тегом: нажат тег клана в шапке.
 * @param onCompare открыть сравнение моего закреплённого игрока с игроком этого профиля.
 * @param scoresSection собирает список скоров под статистикой.
 */
@Composable
fun ProfileRoute(
    onOpenClan: (tag: String) -> Unit,
    onCompare: (myPlayerId: String, playerId: String) -> Unit,
    scoresSection: @Composable () -> ProfileSection,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ProfileScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is ProfileEvent.OpenClan -> onOpenClan(event.tag)
                is ProfileEvent.CompareWithMe -> onCompare(event.myPlayerId, state.playerId)
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
        scores = scoresSection(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onEvent: (ProfileEvent) -> Unit,
    modifier: Modifier = Modifier,
    scores: ProfileSection = ProfileSection.None,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val pinToggleState = rememberPinToggleState()
    val unpinnedMessage = stringResource(R.string.profile_unpinned_message)
    val undoLabel = stringResource(DsR.string.ds_undo)
    // Snackbar живёт только в ответ на нажатие: смена isMyProfile при загрузке его не вызывает.
    val onTogglePin: () -> Unit = {
        val wasPinned = state.isMyProfile
        onEvent(ProfileEvent.ToggleMyProfile)
        snackbarHostState.currentSnackbarData?.dismiss()
        if (wasPinned) {
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = unpinnedMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    // «Отменить» — действие пользователя: булавка играет анимацию.
                    pinToggleState.arm(expectedPinned = true)
                    onEvent(ProfileEvent.ToggleMyProfile)
                }
            }
        }
    }
    Box(modifier = modifier.fillMaxSize().imePadding()) {
        // Булавка в шапке берёт состояние анимации отсюда, чтобы «Отменить» мог её взвести.
        CompositionLocalProvider(LocalPinToggleState provides pinToggleState) {
            ProfileBody(state, onEvent, onTogglePin, scores)
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileBody(
    state: ProfileUiState,
    onEvent: (ProfileEvent) -> Unit,
    onTogglePin: () -> Unit,
    scores: ProfileSection,
) {
    PullToRefreshBox(
        // Пока кэша нет, загрузку показывает индикатор в центре экрана.
        isRefreshing = state.isRefreshing && state.kind == ProfileScreenKind.Content,
        onRefresh = { refreshProfile(onEvent, scores) },
        modifier = Modifier.fillMaxSize(),
    ) {
        val player = state.player
        when {
            player != null -> ProfileContent(
                state = state,
                player = player,
                onEvent = onEvent,
                onTogglePin = onTogglePin,
                scores = scores,
            )
            state.kind == ProfileScreenKind.NotFound -> MessageContent(
                title = stringResource(R.string.profile_not_found_title),
                text = stringResource(R.string.profile_not_found_text, state.playerId),
                onRetry = { onEvent(ProfileEvent.Refresh) },
            )
            state.kind == ProfileScreenKind.Error -> Box(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center,
            ) {
                ErrorState(
                    error = checkNotNull(state.error),
                    onRetry = { onEvent(ProfileEvent.Refresh) },
                )
            }
            else -> LoadingContent()
        }
    }
}

@Composable
private fun LoadingContent(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.profile_loading)
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = description })
    }
}

@Composable
private fun MessageContent(
    title: String,
    text: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        BlStatsButton(text = stringResource(DsR.string.ds_retry), onClick = onRetry)
    }
}
