package io.github.nahaichukplaton.blstats.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.feature.notifications.NotificationsEvent
import io.github.nahaichukplaton.blstats.feature.notifications.NotificationsViewModel

/**
 * Колокольчик истории уведомлений. Точка акцента стоит, пока есть непросмотренное.
 * Описание для TalkBack ставится на кнопку, а не на значок: так оно не зависит от содержимого.
 */
@Composable
fun NotificationsBell(hasUnread: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(
        if (hasUnread) R.string.nav_open_notifications_new else R.string.nav_open_notifications,
    )
    IconButton(onClick = onClick, modifier = modifier.semantics { contentDescription = description }) {
        Box {
            Icon(painter = painterResource(R.drawable.ic_notifications), contentDescription = null)
            if (hasUnread) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .testTag(UnreadDotTag)
                        .background(BlStatsTheme.palette.accentStart),
                )
            }
        }
    }
}

internal const val UnreadDotTag = "notifications-unread-dot"

/**
 * Действие «Clear all» в верхней панели истории уведомлений. Берёт ту же [NotificationsViewModel], что и экран
 * (по записи стека), и скрыто, пока список пуст; подтверждение показывает сам экран.
 */
@Composable
fun NotificationsClearAction(entry: NavBackStackEntry) {
    val viewModel: NotificationsViewModel = hiltViewModel(entry)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    if (!state.isLoading && !state.isEmpty) {
        TextButton(onClick = { viewModel.onEvent(NotificationsEvent.ClearAllClicked) }) {
            Text(stringResource(R.string.notifications_clear_all))
        }
    }
}
