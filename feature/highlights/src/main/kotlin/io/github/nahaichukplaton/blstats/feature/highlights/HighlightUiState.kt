package io.github.nahaichukplaton.blstats.feature.highlights

import io.github.nahaichukplaton.blstats.core.model.DataError
import kotlin.time.Duration

data class HighlightUiState(
    val replay: ReplayState = ReplayState.Preparing,
)

/**
 * Реплей на фрагменте превью.
 *
 * @property url ссылка на веб-просмотрщик, открытый на точке превью.
 * @property stopAt время песни, на котором фрагмент превью заканчивается.
 */
data class ReplayHighlight(val url: String, val stopAt: Duration)

sealed interface ReplayState {
    /** Ищем точку превью карты. */
    data object Preparing : ReplayState

    /** Точка превью неизвестна, поэтому реплей показать нельзя. */
    data class Unavailable(val error: DataError) : ReplayState

    /**
     * Просмотрщик открыт.
     *
     * @property session номер загрузки просмотрщика: растёт при каждом «Повторить».
     */
    data class Open(
        val highlight: ReplayHighlight,
        val session: Int = 0,
        val phase: ReplayPhase = ReplayPhase.Loading,
    ) : ReplayState
}

enum class ReplayPhase {
    /** Просмотрщик грузит страницу, реплей и песню. */
    Loading,

    /** Идёт фрагмент превью. */
    Playing,

    /** Фрагмент превью закончился, реплей на паузе. */
    WindowEnded,

    /** Пользователь смотрит реплей дальше, без остановки в конце фрагмента. */
    Full,
}

sealed interface HighlightEvent {
    /** Повторить поиск точки превью после ошибки. */
    data object Retry : HighlightEvent

    /** Просмотрщик начал проигрывать реплей. */
    data object ReplayStarted : HighlightEvent

    /** Реплей дошёл до конца фрагмента превью и встал на паузу. */
    data object ReplayWindowEnded : HighlightEvent

    /** Страница просмотрщика загрузилась заново (например, после поворота экрана). */
    data object PageReloaded : HighlightEvent

    /** Показать фрагмент ещё раз. */
    data object RepeatReplay : HighlightEvent

    /** Смотреть реплей дальше. */
    data object WatchFullReplay : HighlightEvent
}
