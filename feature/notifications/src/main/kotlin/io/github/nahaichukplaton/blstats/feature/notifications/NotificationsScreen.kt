@file:Suppress("TooManyFunctions")

package io.github.nahaichukplaton.blstats.feature.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationRecord
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.labelRes
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

internal const val NewDotTag = "new-notification-dot"

/**
 * История уведомлений.
 *
 * @param onOpenScore открыть детали скора с этим ID.
 * @param onOpenSettings открыть настройки приложения.
 * @param onFindPlayer открыть поиск игрока, чтобы закрепить профиль.
 */
@Composable
fun NotificationsRoute(
    onOpenScore: (scoreId: Long) -> Unit,
    onOpenSettings: () -> Unit,
    onFindPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onEvent(NotificationsEvent.Started) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onEvent(NotificationsEvent.Stopped) }
    NotificationsScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is NotificationsEvent.OpenScore -> onOpenScore(event.scoreId)
                NotificationsEvent.OpenSettings -> onOpenSettings()
                NotificationsEvent.FindPlayer -> onFindPlayer()
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

@Composable
fun NotificationsScreen(
    state: NotificationsUiState,
    onEvent: (NotificationsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        state.isLoading -> Box(modifier.fillMaxSize())
        state.isEmpty -> EmptyContent(
            state = state,
            onOpenSettings = { onEvent(NotificationsEvent.OpenSettings) },
            onFindPlayer = { onEvent(NotificationsEvent.FindPlayer) },
            modifier = modifier,
        )
        else -> NotificationsList(state = state, onEvent = onEvent, modifier = modifier)
    }
    if (state.confirmingClear) {
        ClearDialog(
            onConfirm = { onEvent(NotificationsEvent.ClearAllConfirmed) },
            onDismiss = { onEvent(NotificationsEvent.ClearAllDismissed) },
        )
    }
}

/** Прокручивается: на крупном шрифте и в альбомной ориентации текст с кнопкой не помещаются целиком. */
@Composable
private fun EmptyContent(
    state: NotificationsUiState,
    onOpenSettings: () -> Unit,
    onFindPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasButton = state.showPinHint || !state.notificationsEnabled
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = if (hasButton) 24.dp else 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when {
            state.showPinHint -> {
                EmptyState(
                    title = stringResource(R.string.notifications_pin_title),
                    description = stringResource(R.string.notifications_pin_text),
                )
                BlStatsButton(text = stringResource(R.string.notifications_find_player), onClick = onFindPlayer)
            }
            !state.notificationsEnabled -> {
                EmptyState(
                    title = stringResource(R.string.notifications_empty_title),
                    description = stringResource(R.string.notifications_turn_on_hint),
                )
                BlStatsButton(text = stringResource(R.string.notifications_open_settings), onClick = onOpenSettings)
            }
            else -> EmptyState(title = stringResource(R.string.notifications_empty_title))
        }
    }
}

/** Над непустой историей: почему новых уведомлений нет. */
@Composable
private fun PinHintCard(onFindPlayer: () -> Unit) {
    BlStatsCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = stringResource(R.string.notifications_pin_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.notifications_pin_text),
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BlStatsButton(text = stringResource(R.string.notifications_find_player), onClick = onFindPlayer)
        }
    }
}

@Composable
private fun NotificationsList(
    state: NotificationsUiState,
    onEvent: (NotificationsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.showPinHint) {
            item(key = "pin-hint") { PinHintCard(onFindPlayer = { onEvent(NotificationsEvent.FindPlayer) }) }
        }
        state.days.forEach { day ->
            item(key = "day-${day.date}") {
                Text(
                    text = dayLabel(day.date, state.today),
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(day.rows, key = { "row-${it.record.id}" }) { row ->
                NotificationCard(
                    row = row,
                    onClick = { onEvent(NotificationsEvent.OpenScore(row.record.scoreId)) },
                )
            }
        }
    }
}

@Composable
private fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.notifications_day_today)
    today.minusDays(1) -> stringResource(R.string.notifications_day_yesterday)
    else -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale()).format(date)
}

@Composable
private fun NotificationCard(row: NotificationRow, onClick: () -> Unit) {
    val newState = stringResource(R.string.notifications_new)
    BlStatsCard(
        onClick = onClick,
        glow = row.isNew,
        modifier = Modifier.semantics { if (row.isNew) stateDescription = newState },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = row.record.avatarUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TitleRow(type = row.record.type, onGlow = row.isNew)
                Text(
                    text = row.record.playerName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.notifications_map_difficulty,
                        row.record.mapName,
                        difficultyName(row.record.difficulty),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Stats(row.record, onGlow = row.isNew)
            }
            if (row.isNew) NewDot(Modifier.align(Alignment.Top))
        }
    }
}

/**
 * Точка у нового уведомления. Только для глаз: TalkBack читает «New» из состояния карточки. Стоит в ряду последней,
 * поэтому текст под неё не заходит. `primary` на правом крае свечения даёт больше 3:1 во всех темах.
 */
@Composable
private fun NewDot(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(8.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .testTag(NewDotTag),
    )
}

@Composable
private fun TitleRow(type: NotificationType, onGlow: Boolean) {
    Text(
        text = stringResource(titleRes(type)),
        style = MaterialTheme.typography.labelMedium,
        color = accentTextColor(onGlow),
    )
}

/** На свечении карточки акцент `primary` не дотягивает до 4,5:1 у левого края, поэтому там текст белый. */
@Composable
private fun accentTextColor(onGlow: Boolean) =
    if (onGlow) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary

/** Точность и PP скора; у побитого скора ещё и точность скора закреплённого игрока. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Stats(record: NotificationRecord, onGlow: Boolean) {
    val locale = currentLocale()
    val numbers = MaterialTheme.typography.labelMedium.tabularNumbers()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = formatAccuracy(record.accuracy, locale), style = numbers, softWrap = false)
        if (record.pp > 0.0) {
            Text(
                text = stringResource(DsR.string.ds_pp_value, formatDecimal(record.pp, locale)),
                style = numbers,
                color = accentTextColor(onGlow),
                softWrap = false,
            )
        }
        record.mineAccuracy?.takeIf { record.type == NotificationType.BeatenScore }?.let { mine ->
            Text(
                text = stringResource(R.string.notifications_your_accuracy, formatAccuracy(mine, locale)),
                style = numbers,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = false,
            )
        }
    }
}

private fun titleRes(type: NotificationType): Int = when (type) {
    NotificationType.NewScore -> DsR.string.ds_new_score
    NotificationType.BeatenScore -> R.string.notifications_title_beaten_score
    NotificationType.TopPpPlay -> R.string.notifications_title_top_pp_play
}

@Composable
private fun difficultyName(apiValue: Int): String =
    Difficulty.fromApiValue(apiValue)?.let { stringResource(it.labelRes()) }.orEmpty()

@Composable
private fun ClearDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notifications_clear_title)) },
        text = { Text(stringResource(R.string.notifications_clear_text)) },
        confirmButton = {
            BlStatsButton(text = stringResource(R.string.notifications_clear_confirm), onClick = onConfirm)
        },
        dismissButton = {
            BlStatsButton(
                text = stringResource(R.string.notifications_clear_cancel),
                onClick = onDismiss,
                style = BlStatsButtonStyle.Secondary,
            )
        },
    )
}

private fun sampleRecord(id: Long, type: NotificationType, detectedAt: Instant) = NotificationRecord(
    id = id,
    type = type,
    scoreId = id,
    playerId = "p$id",
    playerName = "Bob",
    avatarUrl = null,
    leaderboardId = "lb$id",
    mapName = "Sample Song",
    coverUrl = null,
    difficulty = Difficulty.ExpertPlus.apiValue,
    mode = "Standard",
    accuracy = 0.9642,
    pp = 312.4,
    mineAccuracy = if (type == NotificationType.BeatenScore) 0.95 else null,
    minePp = null,
    scorePostedAt = detectedAt,
    detectedAt = detectedAt,
)

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun NotificationsOffPreview() {
    BlStatsTheme {
        BlStatsBackground {
            NotificationsScreen(
                state = NotificationsUiState(isLoading = false, notificationsEnabled = false),
                onEvent = {},
            )
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun NotificationsNoProfilePreview() {
    BlStatsTheme {
        BlStatsBackground {
            NotificationsScreen(
                state = NotificationsUiState(isLoading = false, profilePinned = false),
                onEvent = {},
            )
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun NotificationsScreenPreview() {
    val now = Instant.parse("2026-12-10T12:00:00Z")
    val records = listOf(
        sampleRecord(3, NotificationType.BeatenScore, now),
        sampleRecord(2, NotificationType.NewScore, now.minusSeconds(3600)),
        sampleRecord(1, NotificationType.TopPpPlay, now.minusSeconds(86_400)),
    )
    BlStatsTheme {
        BlStatsBackground {
            NotificationsScreen(
                state = NotificationsUiState(
                    isLoading = false,
                    today = LocalDate.of(2026, 12, 10),
                    days = groupByDay(records, now.minusSeconds(7200), ZoneOffset.UTC),
                ),
                onEvent = {},
            )
        }
    }
}
