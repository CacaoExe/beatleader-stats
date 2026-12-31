package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.feature.maps.navigation.navigateToMap
import kotlinx.serialization.Serializable

/**
 * Самое длинное описание в маршруте, в символах. У настоящих событий оно не длиннее 700, а маршрут попадает в
 * сохранённое состояние приложения, размер которого Android ограничивает: слишком большое роняет приложение.
 */
internal const val MaxDescriptionLength = 4000

/** События BeatLeader. */
@Serializable
data object EventsDestination

/**
 * Страница события. Одно событие по [id] сервер не отдаёт, поэтому всё для шапки лежит в маршруте: так страница
 * восстанавливается и после выгрузки приложения из памяти.
 *
 * @property endsAt когда событие заканчивается, в секундах; 0, если срок не указан.
 * @property playlistId плейлист с картами события; 0, если его нет.
 * @property description готовый текст ([plainDescription]), не длиннее [MaxDescriptionLength].
 */
@Serializable
data class EventDestination(
    val id: Int,
    val name: String = "",
    val imageUrl: String? = null,
    val endsAt: Long = 0,
    val playlistId: Int = 0,
    val description: String = "",
) {
    constructor(event: BeatLeaderEvent) : this(
        id = event.id,
        name = event.name,
        imageUrl = event.imageUrl,
        endsAt = event.endsAt?.epochSecond ?: 0,
        playlistId = event.playlistId ?: 0,
        description = limitDescription(plainDescription(event.description)),
    )

    companion object {
        /** Имена аргументов в `SavedStateHandle`; совпадают с именами свойств. */
        const val ARG_ID = "id"
        const val ARG_NAME = "name"
        const val ARG_IMAGE_URL = "imageUrl"
        const val ARG_ENDS_AT = "endsAt"
        const val ARG_PLAYLIST_ID = "playlistId"
        const val ARG_DESCRIPTION = "description"
    }
}

/** Режет по пробелу, чтобы от адреса в тексте не осталась половина: она открывала бы другую страницу. */
internal fun limitDescription(text: String): String {
    if (text.length <= MaxDescriptionLength) return text
    val cut = text.take(MaxDescriptionLength)
    val lastSpace = cut.indexOfLast { it.isWhitespace() }
    val whole = when {
        lastSpace > 0 -> cut.substring(0, lastSpace).trimEnd()
        cut.last().isHighSurrogate() -> cut.dropLast(1)
        else -> cut
    }
    return "$whole…"
}

/** Повторное нажатие, пока экран уже наверху стека, ничего не открывает. */
fun NavController.navigateToEvents() {
    if (currentBackStackEntry?.destination?.hasRoute<EventsDestination>() == true) return
    navigate(EventsDestination)
}

/** Открывает страницу события. Повторное нажатие, пока она наверху стека, ничего не открывает. */
fun NavController.navigateToEvent(event: BeatLeaderEvent) {
    if (currentBackStackEntry?.destination?.hasRoute<EventDestination>() == true) return
    navigate(EventDestination(event))
}

/**
 * Экраны Events; подключаются в `mapsScreens`.
 * @param onOpenPlayer открыть профиль игрока с этим ID.
 */
internal fun NavGraphBuilder.eventsScreens(
    navController: NavController,
    onOpenPlayer: (playerId: String) -> Unit,
) {
    composable<EventsDestination> {
        EventsRoute(onOpenEvent = { event -> navController.navigateToEvent(event) })
    }
    composable<EventDestination> {
        EventRoute(
            onOpenMap = { map -> navController.navigateToMap(map) },
            onOpenPlayer = onOpenPlayer,
        )
    }
}
