package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.compare.domain.ComparePlayersUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import java.time.Instant
import java.util.Locale
import javax.inject.Inject

/** Закреплённая пара и то, что виджет по ней показывает. */
data class CompareSnapshot(val pin: PinnedComparison?, val state: CompareWidgetState)

/**
 * Данные виджета сравнения, общие у самого виджета и экрана его настройки: закреплённая пара, профили, счёт побед и
 * последний скор соперника, всё из кэша Room, без сети. Сеть обновляет `BackgroundCheck`; счёт берётся только из кэша
 * (`ComparePlayersUseCase.cached`): полное сравнение в фоне не запускается.
 */
// Все зависимости приходят из Hilt; группировать их в подобъекты нет смысла.
@Suppress("LongParameterList")
class CompareWidgetData @Inject constructor(
    private val pinned: PinnedComparisonRepository,
    private val myProfile: MyProfileRepository,
    private val players: PlayerRepository,
    private val scores: ScoreRepository,
    private val comparison: ComparePlayersUseCase,
    private val configs: WidgetConfigStore,
    private val signal: CompareCacheSignal,
) {
    /**
     * Состояние по мере изменений того, что оно показывает: закреплённая пара, мой профиль, профили пары, время
     * обновления пары (его ставит фоновая проверка после скоров, поэтому скоры перечитываются вслед за ним) и
     * [reload] (экран настройки сам догружает данные и просит перечитать), и [CompareCacheSignal] (приложение
     * досчитало пару, в кэше новый счёт и скоры).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(locale: Locale, reload: Flow<Int> = flowOf(0)): Flow<CompareSnapshot> =
        pinned.pinned.distinctUntilChanged().flatMapLatest { pin ->
            if (pin == null) {
                flowOf(CompareSnapshot(null, CompareWidgetState.NoPin))
            } else {
                myProfile.myPlayerId.distinctUntilChanged().flatMapLatest { myId ->
                    combine(
                        players.observePlayer(pin.playerAId),
                        players.observePlayer(pin.playerBId),
                        configs.observeRefreshedAt(compareRefreshKey(pin)),
                        reload,
                        signal.changes,
                    ) { a, b, updatedAt, reloads, signals -> Inputs(a, b, updatedAt, reloads + signals) }
                        .distinctUntilChanged()
                        .mapLatest { CompareSnapshot(pin, build(pin, myId, it, locale)) }
                }
            }
        }

    private data class Inputs(
        val a: Player?,
        val b: Player?,
        val updatedAt: Instant?,
        // Счётчик перечитываний: без него distinctUntilChanged проглотил бы перечитывание при тех же данных игроков.
        val reads: Int,
    )

    private suspend fun build(
        pin: PinnedComparison,
        myId: String?,
        inputs: Inputs,
        locale: Locale,
    ): CompareWidgetState {
        val sides = compareSides(pin, myId)
        val result = if (inputs.a != null && inputs.b != null) comparison.cached(pin.playerAId, pin.playerBId) else null
        val last = scores.getLatestScore(sides.opponentId)
        return compareWidgetState(
            pin = pin,
            myId = myId,
            playerA = inputs.a,
            playerB = inputs.b,
            locale = locale,
            wins = result?.let { CompareWins(it.winsA, it.winsB) },
            opponentScore = last,
            mine = last?.let { scores.getCachedScoreOnMap(sides.meId, it.key) },
            updatedAt = inputs.updatedAt,
        )
    }
}
