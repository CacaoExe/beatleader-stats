package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
import io.github.nahaichukplaton.blstats.feature.maps.description.limitDescription
import io.github.nahaichukplaton.blstats.feature.maps.description.plainDescription
import io.github.nahaichukplaton.blstats.feature.maps.navigation.navigateToMap
import kotlinx.serialization.Serializable

/** Самое длинное описание в маршруте, в символах. У избранных плейлистов оно не длиннее 357 (31.12.2026). */
internal const val MaxDescriptionLength = 2000

/** Избранные плейлисты. */
@Serializable
data object PlaylistsDestination

/**
 * Страница плейлиста. По [playlistId] API отдаёт только карты, поэтому тексты и обложка приходят из строки списка
 * и восстанавливаются вместе с маршрутом. У этих полей есть значения по умолчанию, чтобы пустая строка не ломала
 * маршрут.
 *
 * @property description готовый текст ([plainDescription]), не длиннее [MaxDescriptionLength].
 */
@Serializable
data class PlaylistDestination(
    val playlistId: Int,
    val title: String = "",
    val owner: String = "",
    val description: String = "",
    val coverUrl: String? = null,
) {
    constructor(playlist: FeaturedPlaylist) : this(
        playlistId = playlist.id,
        title = playlist.title,
        owner = playlist.owner,
        description = limitDescription(plainDescription(playlist.description), MaxDescriptionLength),
        coverUrl = playlist.coverUrl,
    )

    companion object {
        /** Имена аргументов в `SavedStateHandle`; совпадают с именами свойств. */
        const val ARG_ID = "playlistId"
        const val ARG_TITLE = "title"
        const val ARG_OWNER = "owner"
        const val ARG_DESCRIPTION = "description"
        const val ARG_COVER_URL = "coverUrl"
    }
}

/** Повторное нажатие, пока экран уже наверху стека, ничего не открывает. */
fun NavController.navigateToPlaylists() {
    if (currentBackStackEntry?.destination?.hasRoute<PlaylistsDestination>() == true) return
    navigate(PlaylistsDestination)
}

/** Открывает страницу плейлиста. Повторное нажатие, пока она наверху стека, ничего не открывает. */
internal fun NavController.navigateToPlaylist(playlist: FeaturedPlaylist) {
    if (currentBackStackEntry?.destination?.hasRoute<PlaylistDestination>() == true) return
    navigate(PlaylistDestination(playlist))
}

/**
 * Экраны Playlists; подключаются в `mapsScreens`.
 */
internal fun NavGraphBuilder.playlistsScreens(navController: NavController) {
    composable<PlaylistsDestination> {
        PlaylistsRoute(onOpenPlaylist = { playlist -> navController.navigateToPlaylist(playlist) })
    }
    composable<PlaylistDestination> {
        PlaylistRoute(onOpenMap = { map -> navController.navigateToMap(map) })
    }
}
