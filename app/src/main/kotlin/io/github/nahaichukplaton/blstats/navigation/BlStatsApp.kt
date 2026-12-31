package io.github.nahaichukplaton.blstats.navigation

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.nahaichukplaton.blstats.AppLink
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.feature.clans.navigation.clanScreens
import io.github.nahaichukplaton.blstats.feature.clans.navigation.navigateToClan
import io.github.nahaichukplaton.blstats.feature.clans.navigation.navigateToClanRanking
import io.github.nahaichukplaton.blstats.feature.clans.navigation.navigateToGlobalMap
import io.github.nahaichukplaton.blstats.feature.highlights.navigation.highlightScreen
import io.github.nahaichukplaton.blstats.feature.highlights.navigation.navigateToHighlight
import io.github.nahaichukplaton.blstats.feature.maps.navigation.mapListSection
import io.github.nahaichukplaton.blstats.feature.maps.navigation.mapsScreens
import io.github.nahaichukplaton.blstats.feature.maps.navigation.navigateToMaps
import io.github.nahaichukplaton.blstats.feature.notifications.NotificationsDestination
import io.github.nahaichukplaton.blstats.feature.notifications.navigateToNotifications
import io.github.nahaichukplaton.blstats.feature.notifications.notificationsScreen
import io.github.nahaichukplaton.blstats.feature.profile.ProfileSection
import io.github.nahaichukplaton.blstats.feature.profile.navigation.navigateToProfile
import io.github.nahaichukplaton.blstats.feature.profile.navigation.profileScreen
import io.github.nahaichukplaton.blstats.feature.scores.list.rememberScoresSection
import io.github.nahaichukplaton.blstats.feature.scores.navigation.mapLeaderboardScreen
import io.github.nahaichukplaton.blstats.feature.scores.navigation.navigateToMapLeaderboard
import io.github.nahaichukplaton.blstats.feature.scores.navigation.navigateToScoreDetails
import io.github.nahaichukplaton.blstats.feature.scores.navigation.scoreDetailsScreen
import io.github.nahaichukplaton.blstats.feature.search.SearchRoute
import io.github.nahaichukplaton.blstats.feature.search.followedactivity.FollowedActivityRoute
import io.github.nahaichukplaton.blstats.feature.search.follows.FollowsRoute
import io.github.nahaichukplaton.blstats.feature.settings.SettingsRoute
import io.github.nahaichukplaton.blstats.home.HomeRoute
import io.github.nahaichukplaton.blstats.myprofile.MyProfileRoute

/**
 * Корень интерфейса: нижняя панель с двумя вкладками и граф навигации.
 *
 * @param link куда перейти сразу после запуска (из уведомления); [onLinkHandled] сообщает, что переход сделан.
 */
@Composable
fun BlStatsApp(
    modifier: Modifier = Modifier,
    link: AppLink? = null,
    onLinkHandled: () -> Unit = {},
    topBarViewModel: TopBarViewModel = hiltViewModel(),
) {
    val hasUnread by topBarViewModel.hasUnreadNotifications.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    OpenLink(navController, link, onLinkHandled)
    // Стек читается заново при каждом переходе: от него зависит подсвеченная вкладка.
    val backStackEntry by navController.currentBackStackEntryAsState()
    val selected = remember(backStackEntry) { selectedTab(navController::isOnBackStack) }
    val topBar = remember(backStackEntry) {
        topBarFor(
            isCurrent = { route -> backStackEntry?.destination?.hasRoute(route) == true },
            openedByMyProfileTab = navController.previousBackStackEntry?.destination
                ?.hasRoute(MyProfileDestination::class) == true,
            mapSection = backStackEntry?.mapListSection(),
        )
    }

    // Системные панели вместе с вырезом камеры: в альбомной ориентации они оказываются сбоку.
    val screenInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)

    BlStatsBackground(modifier = modifier) {
        Scaffold(
            containerColor = Color.Transparent,
            // Содержимое не заходит под системные панели и вырез камеры; фон рисуется и под ними.
            contentWindowInsets = screenInsets,
            topBar = {
                if (topBar != null) {
                    AppTopBar(
                        bar = topBar,
                        notificationsEntry = backStackEntry?.takeIf {
                            it.destination.hasRoute<NotificationsDestination>()
                        },
                        hasUnreadNotifications = hasUnread,
                        onOpenNotifications = { navController.navigateToNotifications() },
                        onOpenSettings = { navController.openSettings() },
                        windowInsets = screenInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                    )
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = Color.Transparent,
                    windowInsets = screenInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ) {
                    TopLevelDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = destination == selected,
                            onClick = {
                                when (tabClick(selected = selected, tapped = destination)) {
                                    TabClick.PopToRoot ->
                                        navController.popBackStack(destination.route, inclusive = false)
                                    TabClick.Switch -> navController.navigateToTopLevel(destination)
                                }
                            },
                            icon = { Icon(painter = painterResource(destination.iconRes), contentDescription = null) },
                            label = { Text(text = stringResource(destination.labelRes)) },
                        )
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = HomeDestination,
                // Отступы Scaffold помечаются потреблёнными: imePadding() на экранах добавит только
                // ту часть клавиатуры, что выше нижней панели, без двойного отступа.
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                composable<HomeDestination> {
                    HomeRoute(
                        onOpenLeaderboard = { navController.openLeaderboard() },
                        onOpenFollows = { navController.navigate(FollowsDestination) { launchSingleTop = true } },
                        onOpenCompare = { navController.navigate(CompareDestination()) { launchSingleTop = true } },
                        onOpenMaps = { navController.navigateToMaps() },
                        onOpenClans = { navController.navigateToClanRanking() },
                        onFindPlayer = { navController.openLeaderboard() },
                        onOpenFollowedActivity = {
                            navController.navigate(FollowedActivityDestination) { launchSingleTop = true }
                        },
                    )
                }
                composable<LeaderboardDestination> {
                    SearchRoute(onPlayerClick = { playerId -> navController.navigateToProfile(playerId) })
                }
                composable<FollowsDestination> {
                    FollowsRoute(
                        onPlayerClick = { playerId -> navController.navigateToProfile(playerId) },
                        onFindPlayer = { navController.openLeaderboard() },
                    )
                }
                composable<FollowedActivityDestination> {
                    FollowedActivityRoute(
                        onPlayerClick = { playerId -> navController.navigateToProfile(playerId) },
                        onScoreClick = { scoreId -> navController.navigateToScoreDetails(scoreId) },
                        onFindPlayer = { navController.openLeaderboard() },
                    )
                }
                composable<MyProfileDestination> {
                    MyProfileRoute(
                        onOpenProfile = { playerId -> navController.navigateToProfile(playerId) },
                        onFindPlayer = { navController.openLeaderboard() },
                        onLeave = { navController.popBackStack() },
                    )
                }
                compareScreens(navController)
                composable<SettingsDestination> { SettingsRoute() }
                // Общие экраны: открываются и с «Главной» (через лидерборд), и из «Моего профиля».
                profileScreen(
                    onOpenClan = { tag -> navController.navigateToClan(tag) },
                    onCompare = { myPlayerId, playerId ->
                        navController.navigateToCompare(playerAId = myPlayerId, playerBId = playerId)
                    },
                    scoresSection = {
                        // rememberScoresSection кэширует секцию по обработчику, поэтому он запоминается.
                        val onScoreClick = remember(navController) {
                            fun(scoreId: Long) = navController.navigateToScoreDetails(scoreId)
                        }
                        val section = rememberScoresSection(onScoreClick = onScoreClick)
                        remember(section) { ProfileSection(refresh = section.refresh, items = section.items) }
                    },
                )
                scoreDetailsScreen(
                    onOpenHighlight = { scoreId, mapHash -> navController.navigateToHighlight(scoreId, mapHash) },
                    onOpenMapLeaderboard = { leaderboardId -> navController.navigateToMapLeaderboard(leaderboardId) },
                    onOpenPlayer = { playerId -> navController.navigateToProfile(playerId) },
                )
                mapLeaderboardScreen(
                    onOpenPlayer = { playerId -> navController.navigateToProfile(playerId) },
                    onOpenScore = { scoreId -> navController.navigateToScoreDetails(scoreId) },
                )
                clanScreens(
                    onOpenClan = { tag -> navController.navigateToClan(tag) },
                    onOpenGlobalMap = { navController.navigateToGlobalMap() },
                    onFindPlayer = { navController.openLeaderboard() },
                    onOpenPlayer = { playerId -> navController.navigateToProfile(playerId) },
                    onOpenMapLeaderboard = { leaderboardId -> navController.navigateToMapLeaderboard(leaderboardId) },
                )
                mapsScreens(
                    navController = navController,
                    onOpenMapLeaderboard = { leaderboardId -> navController.navigateToMapLeaderboard(leaderboardId) },
                    onOpenPlayer = { playerId -> navController.navigateToProfile(playerId) },
                )
                highlightScreen()
                notificationsScreen(
                    onOpenScore = { scoreId -> navController.navigateToScoreDetails(scoreId) },
                    onOpenSettings = { navController.openSettings() },
                    onFindPlayer = { navController.openLeaderboard() },
                )
            }
        }
    }
}

/**
 * Верхняя панель: название, стрелка «назад», колокольчик уведомлений и шестерёнка настроек, если [bar] их требует.
 *
 * Стрелка делает то же, что системная кнопка «назад», и учитывает перехват на самом экране.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppTopBar(
    bar: TopBar.Title,
    notificationsEntry: NavBackStackEntry?,
    hasUnreadNotifications: Boolean,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    windowInsets: WindowInsets,
) {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    TopAppBar(
        title = { Text(text = stringResource(bar.titleRes)) },
        navigationIcon = {
            if (bar.showBack) {
                IconButton(onClick = { backDispatcher?.onBackPressed() }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_nav_back),
                        contentDescription = stringResource(R.string.nav_back),
                    )
                }
            }
        },
        actions = {
            if (bar.showClearAll && notificationsEntry != null) NotificationsClearAction(notificationsEntry)
            if (bar.showNotifications) {
                NotificationsBell(hasUnread = hasUnreadNotifications, onClick = onOpenNotifications)
            }
            if (bar.showSettings) {
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        painter = painterResource(R.drawable.ic_nav_settings),
                        contentDescription = stringResource(R.string.nav_open_settings),
                    )
                }
            }
        },
        windowInsets = windowInsets,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
        ),
    )
}

/** Экран вкладки лежит в стеке навигации. `getBackStackEntry` бросает исключение, если экрана там нет. */
private fun NavController.isOnBackStack(destination: TopLevelDestination): Boolean =
    runCatching { getBackStackEntry(destination.route) }.isSuccess

/** Переключение вкладки между «Главной» и «Моим профилем». Стек вкладки, с которой уходим, сохраняется. */
private fun NavController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = destination.restoresState
    }
}

internal fun NavController.openLeaderboard() =
    navigate(LeaderboardDestination(showFollowing = false)) { launchSingleTop = true }

internal fun NavController.openSettings() = navigate(SettingsDestination) { launchSingleTop = true }

/** Открывает экран по ссылке из уведомления поверх «Главной» и сообщает, что ссылка обработана. */
@Composable
private fun OpenLink(navController: NavController, link: AppLink?, onLinkHandled: () -> Unit) {
    LaunchedEffect(link) {
        when (link) {
            is AppLink.ScoreDetails -> navController.navigateToScoreDetails(link.scoreId)
            is AppLink.PlayerProfile -> navController.navigateToProfile(link.playerId)
            is AppLink.Comparison -> navController.navigateToCompare(link.playerAId, link.playerBId)
            AppLink.FindPlayer -> navController.openLeaderboard()
            null -> return@LaunchedEffect
        }
        onLinkHandled()
    }
}
