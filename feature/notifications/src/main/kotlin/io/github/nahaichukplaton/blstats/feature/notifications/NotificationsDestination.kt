package io.github.nahaichukplaton.blstats.feature.notifications

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** История уведомлений. */
@Serializable
data object NotificationsDestination

/** Повторное нажатие, пока история уже наверху стека, ничего не открывает. */
fun NavController.navigateToNotifications() {
    if (currentBackStackEntry?.destination?.hasRoute<NotificationsDestination>() == true) return
    navigate(NotificationsDestination)
}

/**
 * Добавляет экран истории уведомлений в граф навигации.
 *
 * @param onOpenScore открыть детали скора с этим ID.
 * @param onOpenSettings открыть настройки приложения.
 * @param onFindPlayer открыть поиск игрока, чтобы закрепить профиль.
 */
fun NavGraphBuilder.notificationsScreen(
    onOpenScore: (scoreId: Long) -> Unit,
    onOpenSettings: () -> Unit,
    onFindPlayer: () -> Unit,
) {
    composable<NotificationsDestination> {
        NotificationsRoute(onOpenScore = onOpenScore, onOpenSettings = onOpenSettings, onFindPlayer = onFindPlayer)
    }
}
