package io.github.nahaichukplaton.blstats.feature.search

import io.github.nahaichukplaton.blstats.core.data.model.PlayerRankingPage
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.model.DataResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Загружает рейтинг для [SearchViewModel] и пишет его в [uiState]: рейтинг, страницу и число страниц.
 *
 * Новая загрузка отменяет предыдущую, поэтому ответ на старую страницу не затирает новую.
 *
 * @param position место в рейтинге; `null` — рейтинг без страниц, только его верх (выбор игрока для сравнения).
 */
internal class RankingLoader(
    private val scope: CoroutineScope,
    private val playerRepository: PlayerRepository,
    private val position: RankingPosition?,
    private val uiState: MutableStateFlow<SearchUiState>,
) {
    private var job: Job? = null

    /** Страна, для которой запрошен рейтинг (`null` — мировой), и был ли он вообще запрошен. */
    private var country: String? = null
    private var requested = false

    /** Показывает рейтинг страны [country] (`null` — мировой). Уже запрошенный заново не грузится. */
    fun show(country: String?) {
        if (requested && country == this.country) return
        this.country = country
        requested = true
        position?.open(country)
        load()
    }

    /** Какой рейтинг нужен, пока неизвестно: загрузка прекращается до следующего [show]. */
    fun hold() {
        job?.cancel()
        requested = false
        uiState.update { it.copy(topPlayers = TopPlayers.Loading) }
    }

    /**
     * Открывает страницу [page]. Номер на экране меняется сразу, а запрос ждёт [PageDelayMillis]: быстрые нажатия
     * дают один запрос на последнюю выбранную страницу. Открытая страница грузится заново, только если не загрузилась.
     */
    fun openPage(page: Int) {
        val pageCount = position?.pageCount
        if (position == null || pageCount == null || !requested) return
        val target = page.coerceIn(1, pageCount)
        if (target == position.page) {
            retryFailed()
        } else {
            position.goTo(target)
            load(delayMillis = PageDelayMillis)
        }
    }

    /** Повторяет загрузку той же страницы, если она не удалась. */
    fun retryFailed() {
        if (uiState.value.topPlayers is TopPlayers.Failed) load()
    }

    private fun load(delayMillis: Long = 0) {
        job?.cancel()
        val page = position?.page ?: 1
        uiState.update { it.copy(topPlayers = TopPlayers.Loading, page = page, pageCount = position?.pageCount) }
        job = scope.launch {
            delay(delayMillis)
            when (val result = playerRepository.topPlayers(country, page)) {
                is DataResult.Success -> onLoaded(page, result.data)
                is DataResult.Failure -> uiState.update { it.copy(topPlayers = TopPlayers.Failed(result.error)) }
            }
        }
    }

    private fun onLoaded(page: Int, ranking: PlayerRankingPage) {
        position?.updatePageCount(ranking.pageCount)
        if (position != null && page > ranking.pageCount) {
            // Рейтинг стал короче, пока страница была сохранена: открываем последнюю.
            position.goTo(ranking.pageCount)
            load()
        } else {
            uiState.update {
                it.copy(topPlayers = TopPlayers.Loaded(ranking.players), pageCount = position?.pageCount)
            }
        }
    }

    companion object {
        /** Пауза после последнего выбора страницы, чтобы не слать запрос на каждое нажатие. */
        const val PageDelayMillis = 250L
    }
}
