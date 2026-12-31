package io.github.nahaichukplaton.blstats.feature.maps.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.feature.maps.events.eventsScreens
import io.github.nahaichukplaton.blstats.feature.maps.events.navigateToEvents
import io.github.nahaichukplaton.blstats.feature.maps.home.MapsRoute
import io.github.nahaichukplaton.blstats.feature.maps.list.MapListRoute
import io.github.nahaichukplaton.blstats.feature.maps.map.MapRoute
import io.github.nahaichukplaton.blstats.feature.maps.playlists.navigateToPlaylists
import io.github.nahaichukplaton.blstats.feature.maps.playlists.playlistsScreens
import io.github.nahaichukplaton.blstats.feature.maps.trending.navigateToTrending
import io.github.nahaichukplaton.blstats.feature.maps.trending.trendingScreens
import kotlinx.serialization.Serializable

/** Первый экран раздела «Maps». */
@Serializable
data object MapsDestination

/**
 * Список карт раздела.
 *
 * @property section имя [MapListSection]; строкой, а не enum: сериализатор enum в маршруте ищется по имени класса,
 * которое R8 меняет.
 */
@Serializable
data class MapListDestination(val section: String) {
    constructor(section: MapListSection) : this(section.name)

    companion object {
        /** Имя аргумента в `SavedStateHandle`; совпадает с именем свойства. */
        const val ARG_SECTION = "section"
    }
}

/**
 * Страница карты. Карта загружается по [hash], остальное — то, что уже было видно в строке списка: оно показывается,
 * пока карта грузится. У этих полей есть значения по умолчанию, чтобы пустая строка не ломала маршрут.
 */
@Serializable
data class MapDestination(
    val hash: String,
    val name: String = "",
    val author: String = "",
    val mapper: String = "",
    val coverUrl: String? = null,
) {
    constructor(map: BeatMap) : this(
        hash = map.info.hash,
        name = map.info.name,
        author = map.info.author,
        mapper = map.info.mapper,
        coverUrl = map.info.coverUrl,
    )

    companion object {
        /** Имена аргументов в `SavedStateHandle`; совпадают с именами свойств. */
        const val ARG_HASH = "hash"
        const val ARG_NAME = "name"
        const val ARG_AUTHOR = "author"
        const val ARG_MAPPER = "mapper"
        const val ARG_COVER_URL = "coverUrl"
    }
}

/** Повторное нажатие, пока экран уже наверху стека, ничего не открывает. */
fun NavController.navigateToMaps(navOptions: NavOptions? = null) {
    if (currentBackStackEntry?.destination?.hasRoute<MapsDestination>() == true) return
    navigate(MapsDestination, navOptions)
}

/** Повторное нажатие, пока список уже наверху стека, ничего не открывает. */
fun NavController.navigateToMapList(section: MapListSection, navOptions: NavOptions? = null) {
    if (currentBackStackEntry?.destination?.hasRoute<MapListDestination>() == true) return
    navigate(MapListDestination(section), navOptions)
}

/** Открывает страницу карты. Повторное нажатие, пока она наверху стека, ничего не открывает. */
fun NavController.navigateToMap(map: BeatMap, navOptions: NavOptions? = null) {
    if (currentBackStackEntry?.destination?.hasRoute<MapDestination>() == true) return
    navigate(MapDestination(map), navOptions)
}

/** Раздел открытого списка карт для заголовка верхней панели; `null`, если открыт другой экран. */
fun NavBackStackEntry.mapListSection(): MapListSection? =
    if (destination.hasRoute<MapListDestination>()) mapListSectionOf(toRoute<MapListDestination>().section) else null

/** Раздел по имени из маршрута; неизвестное имя даёт [MapListSection.All]. */
internal fun mapListSectionOf(name: String?): MapListSection =
    MapListSection.entries.firstOrNull { it.name == name } ?: MapListSection.All

/**
 * Добавляет экраны раздела «Maps» в граф навигации. Переходы внутри раздела модуль делает сам через [navController],
 * в другие модули — через `:app`.
 *
 * @param onOpenMapLeaderboard открыть лидерборд карты с этим ID.
 * @param onOpenPlayer открыть профиль игрока с этим ID.
 */
fun NavGraphBuilder.mapsScreens(
    navController: NavController,
    onOpenMapLeaderboard: (leaderboardId: String) -> Unit,
    onOpenPlayer: (playerId: String) -> Unit,
) {
    composable<MapsDestination> {
        MapsRoute(
            onOpenSection = { section -> navController.navigateToMapList(section) },
            onOpenTrending = { navController.navigateToTrending() },
            onOpenEvents = { navController.navigateToEvents() },
            onOpenPlaylists = { navController.navigateToPlaylists() },
        )
    }
    composable<MapListDestination> {
        MapListRoute(onOpenMap = { map -> navController.navigateToMap(map) })
    }
    composable<MapDestination> {
        MapRoute(onOpenMapLeaderboard = onOpenMapLeaderboard)
    }
    trendingScreens(navController)
    playlistsScreens(navController)
    eventsScreens(navController, onOpenPlayer = onOpenPlayer)
}
