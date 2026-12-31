package io.github.nahaichukplaton.blstats.navigation

import androidx.annotation.StringRes
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.feature.clans.navigation.ClanDestination
import io.github.nahaichukplaton.blstats.feature.clans.navigation.ClanRankingDestination
import io.github.nahaichukplaton.blstats.feature.clans.navigation.GlobalMapDestination
import io.github.nahaichukplaton.blstats.feature.highlights.navigation.HighlightDestination
import io.github.nahaichukplaton.blstats.feature.maps.events.EventDestination
import io.github.nahaichukplaton.blstats.feature.maps.events.EventsDestination
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapDestination
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapListDestination
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapsDestination
import io.github.nahaichukplaton.blstats.feature.maps.playlists.PlaylistDestination
import io.github.nahaichukplaton.blstats.feature.maps.playlists.PlaylistsDestination
import io.github.nahaichukplaton.blstats.feature.maps.trending.TrendingDestination
import io.github.nahaichukplaton.blstats.feature.notifications.NotificationsDestination
import io.github.nahaichukplaton.blstats.feature.profile.navigation.ProfileDestination
import io.github.nahaichukplaton.blstats.feature.scores.navigation.MapLeaderboardDestination
import io.github.nahaichukplaton.blstats.feature.scores.navigation.ScoreDetailsDestination
import kotlin.reflect.KClass

/**
 * Экраны, которые открываются поверх вкладок. У них есть верхняя панель с названием и стрелкой
 * «назад»; у корневых экранов вкладок своя панель, см. [topBarFor].
 *
 * @property hasSettings шестерёнка настроек есть и тогда, когда на экране есть стрелка «назад».
 * @property hasClearAll в панели есть действие «Clear all» (история уведомлений; видимость решает сам экран).
 */
enum class InnerScreen(
    val route: KClass<*>,
    @StringRes val titleRes: Int,
    val hasSettings: Boolean = false,
    val hasClearAll: Boolean = false,
) {
    Profile(ProfileDestination::class, R.string.screen_profile),
    ScoreDetails(ScoreDetailsDestination::class, R.string.screen_score_details),
    MapLeaderboard(MapLeaderboardDestination::class, R.string.screen_map_leaderboard),
    Clan(ClanDestination::class, R.string.screen_clan),
    GlobalMap(GlobalMapDestination::class, R.string.screen_global_map),
    Maps(MapsDestination::class, R.string.screen_maps, hasSettings = true),

    /** Название зависит от раздела, см. [mapListTitleRes]; здесь — общее, для всех карт. */
    MapList(MapListDestination::class, R.string.screen_maps_all, hasSettings = true),
    MapPage(MapDestination::class, R.string.screen_map, hasSettings = true),
    MapsTrending(TrendingDestination::class, R.string.screen_maps_trending, hasSettings = true),
    MapsPlaylists(PlaylistsDestination::class, R.string.screen_maps_playlists, hasSettings = true),
    MapsPlaylist(PlaylistDestination::class, R.string.screen_maps_playlist, hasSettings = true),
    MapsEvents(EventsDestination::class, R.string.screen_maps_events, hasSettings = true),
    EventPage(EventDestination::class, R.string.screen_event, hasSettings = true),
    Highlight(HighlightDestination::class, R.string.screen_highlight),
    PickPlayer(ComparePickDestination::class, R.string.screen_pick_player),
    Leaderboard(LeaderboardDestination::class, R.string.screen_leaderboard, hasSettings = true),
    ClanRanking(ClanRankingDestination::class, R.string.screen_clan_ranking, hasSettings = true),
    Follows(FollowsDestination::class, R.string.screen_follows, hasSettings = true),
    FollowedActivity(FollowedActivityDestination::class, R.string.screen_followed_activity, hasSettings = true),
    Compare(CompareDestination::class, R.string.screen_compare, hasSettings = true),
    Settings(SettingsDestination::class, R.string.screen_settings),
    Notifications(NotificationsDestination::class, R.string.screen_notifications, hasClearAll = true),
}

/**
 * Экран поверх вкладки, который сейчас на экране; `null` для корневого экрана вкладки.
 *
 * @param isCurrent открыт ли сейчас экран с этим маршрутом.
 */
fun innerScreen(isCurrent: (route: KClass<*>) -> Boolean): InnerScreen? =
    InnerScreen.entries.firstOrNull { isCurrent(it.route) }

/** Название списка карт: у экрана одна запись в [InnerScreen] на все разделы. */
@StringRes
internal fun mapListTitleRes(section: MapListSection): Int = when (section) {
    MapListSection.Ranked -> R.string.screen_maps_ranked
    MapListSection.Curated -> R.string.screen_maps_curated
    MapListSection.All -> R.string.screen_maps_all
}

/**
 * Показывать ли стрелку «назад».
 *
 * Вкладка «Мой профиль» сама открывает профиль закреплённого игрока: он и есть её содержимое,
 * возвращаться с него некуда.
 *
 * @param openedByMyProfileTab под экраном в стеке лежит вкладка «Мой профиль».
 */
fun showsBackArrow(screen: InnerScreen, openedByMyProfileTab: Boolean): Boolean =
    !(screen == InnerScreen.Profile && openedByMyProfileTab)

/** Верхняя панель экрана. */
sealed interface TopBar {
    /**
     * Панель с названием.
     *
     * @property showBack стрелка «назад» слева.
     * @property showSettings шестерёнка настроек справа.
     * @property showClearAll действие «Clear all» справа (только история уведомлений).
     * @property showNotifications колокольчик истории уведомлений слева от шестерёнки (производное от [showSettings]).
     */
    data class Title(
        @StringRes val titleRes: Int,
        val showBack: Boolean,
        val showSettings: Boolean,
        val showClearAll: Boolean = false,
    ) : TopBar {
        /** Колокольчик стоит слева от шестерёнки везде, где есть она. */
        val showNotifications: Boolean get() = showSettings
    }
}

/**
 * Верхняя панель текущего экрана; `null`, если экран неизвестен и панели нет.
 *
 * Шестерёнка настроек есть у «Главной», «Моего профиля», профиля внутри этой вкладки и у экранов с
 * [InnerScreen.hasSettings], где она стоит вместе со стрелкой «назад»; на остальных экранах только
 * стрелка. Заголовок «Главной» — название приложения, чтобы слово «Главная» не повторялось в панели
 * и в подписи вкладки.
 *
 * @param isCurrent открыт ли сейчас экран с этим маршрутом.
 * @param openedByMyProfileTab под экраном в стеке лежит вкладка «Мой профиль».
 * @param mapSection раздел открытого списка карт, если на экране он.
 */
fun topBarFor(
    isCurrent: (route: KClass<*>) -> Boolean,
    openedByMyProfileTab: Boolean,
    mapSection: MapListSection? = null,
): TopBar.Title? =
    when {
        isCurrent(HomeDestination::class) ->
            TopBar.Title(R.string.app_name, showBack = false, showSettings = true)
        isCurrent(MyProfileDestination::class) ->
            TopBar.Title(R.string.nav_my_profile, showBack = false, showSettings = true)
        else -> innerScreen(isCurrent)?.let { screen ->
            val showBack = showsBackArrow(screen, openedByMyProfileTab)
            val sectionTitle = mapSection?.takeIf { screen == InnerScreen.MapList }?.let(::mapListTitleRes)
            TopBar.Title(
                sectionTitle ?: screen.titleRes,
                showBack = showBack,
                showSettings = screen.hasSettings || !showBack,
                showClearAll = screen.hasClearAll,
            )
        }
    }
