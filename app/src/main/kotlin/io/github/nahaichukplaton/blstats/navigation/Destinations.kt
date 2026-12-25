package io.github.nahaichukplaton.blstats.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.nahaichukplaton.blstats.R
import kotlinx.serialization.Serializable

@Serializable
data object HomeDestination

/**
 * Лидерборд: поиск игроков и топ.
 *
 * @property showFollowing показывать ли подписки закреплённого игрока. Имя поля совпадает с
 * `SearchViewModel.ARG_SHOW_FOLLOWING`, его проверяет `ArgKeysTest`.
 */
@Serializable
data class LeaderboardDestination(val showFollowing: Boolean)

@Serializable
data object FollowsDestination

@Serializable
data object FollowedActivityDestination

@Serializable
data object MyProfileDestination

/**
 * Сравнение. Без аргументов экран берёт закреплённую пару. Аргументы (виджет сравнения, «Compare with me») задают
 * пару временного сравнения: оно живёт, пока открыт экран, а сортировка и фильтр карт в нём не сохраняются.
 * Имена полей читает `CompareViewModel` из `SavedStateHandle`.
 *
 * @property playerA ID игрока слева; `null` — пара не задана.
 * @property playerB ID игрока справа.
 */
@Serializable
data class CompareDestination(val playerA: String? = null, val playerB: String? = null)

/** Пара временного сравнения; `null` — обычное сравнение, без пары в маршруте. */
internal val CompareDestination.pair: Pair<String, String>?
    get() = if (playerA != null && playerB != null) playerA to playerB else null

@Serializable
data object SettingsDestination

/**
 * Выбор игрока для сравнения: тот же поиск, но нажатие на игрока возвращает его на экран сравнения.
 *
 * @property slot имя [CompareSlot], в который выбирают игрока.
 */
@Serializable
data class ComparePickDestination(val slot: String)

/**
 * Вкладки нижней панели, в порядке показа.
 *
 * @property restoresState восстанавливать ли вкладку такой, какой её оставили. «Мой профиль»
 * каждый раз открывается заново, чтобы показать игрока, закреплённого сейчас, а не раньше.
 */
enum class TopLevelDestination(
    val route: Any,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
    val restoresState: Boolean = true,
) {
    Home(route = HomeDestination, labelRes = R.string.nav_home, iconRes = R.drawable.ic_nav_home),
    MyProfile(
        route = MyProfileDestination,
        labelRes = R.string.nav_my_profile,
        iconRes = R.drawable.ic_nav_profile,
        restoresState = false,
    ),
}

/**
 * Вкладка, которую подсветить в нижней панели.
 *
 * Экраны профиля и скоров общие для вкладок, поэтому вкладка определяется не по текущему экрану,
 * а по стеку: «Главная» лежит в его основании всегда, «Мой профиль» открывается поверх неё.
 *
 * @param isOnBackStack есть ли экран вкладки в стеке навигации.
 */
fun selectedTab(isOnBackStack: (TopLevelDestination) -> Boolean): TopLevelDestination =
    TopLevelDestination.entries.lastOrNull { it != TopLevelDestination.Home && isOnBackStack(it) }
        ?: TopLevelDestination.Home

/** Что делает нажатие на вкладку нижней панели. */
enum class TabClick {
    /** Вернуться к корню стека вкладки. */
    PopToRoot,

    /** Переключиться на вкладку. */
    Switch,
}

/**
 * Нажатие на «Главную», пока она уже выбрана, возвращает к её корню: «Главная» — хаб, и из глубины
 * её стека иначе не вернуться (переключение вкладки восстановило бы только что снятый стек).
 * «Мой профиль» повторным нажатием остаётся как был: возврат к его корню закрыл бы вкладку сама собой.
 */
fun tabClick(selected: TopLevelDestination, tapped: TopLevelDestination): TabClick =
    if (tapped == TopLevelDestination.Home && selected == TopLevelDestination.Home) {
        TabClick.PopToRoot
    } else {
        TabClick.Switch
    }
