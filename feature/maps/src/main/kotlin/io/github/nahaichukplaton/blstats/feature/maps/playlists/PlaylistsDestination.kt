package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.nahaichukplaton.blstats.feature.maps.navigation.navigateToMap
import kotlinx.serialization.Serializable

/** Избранные плейлисты. */
@Serializable
data object PlaylistsDestination

/** Повторное нажатие, пока экран уже наверху стека, ничего не открывает. */
fun NavController.navigateToPlaylists() {
    if (currentBackStackEntry?.destination?.hasRoute<PlaylistsDestination>() == true) return
    navigate(PlaylistsDestination)
}

/**
 * Экраны Playlists; подключаются в `mapsScreens`.
 */
internal fun NavGraphBuilder.playlistsScreens(navController: NavController) {
    composable<PlaylistsDestination> {
        PlaylistsRoute(onOpenMap = { map -> navController.navigateToMap(map) })
    }
}
