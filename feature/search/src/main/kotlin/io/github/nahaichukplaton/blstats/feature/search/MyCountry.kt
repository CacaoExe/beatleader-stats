package io.github.nahaichukplaton.blstats.feature.search

import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.model.DataResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

private const val CountryCodeLength = 2

/** Страна закреплённого профиля для переключателя рейтинга на лидерборде. */
internal sealed interface MyCountry {
    /** Профиль не закреплён или страна у него неизвестна. */
    data object None : MyCountry

    /** Профиля нет в кэше, он загружается. */
    data object Pending : MyCountry

    /** Профиля нет в кэше и загрузить его не удалось; повтор ([retry] в [myCountry]) читает страну заново. */
    data object Failed : MyCountry

    /** [code] — двухбуквенный код в верхнем регистре (`FR`). */
    data class Known(val code: String) : MyCountry
}

/**
 * Страна закреплённого профиля: из кэша, а если профиля там нет, после загрузки (один раз на профиль).
 * Каждое значение [retry] запускает чтение заново: так повтор после сбоя сети находит страну.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun myCountry(
    myProfileRepository: MyProfileRepository,
    playerRepository: PlayerRepository,
    retry: Flow<Int>,
): Flow<MyCountry> = combine(myProfileRepository.myPlayerId.distinctUntilChanged(), retry) { playerId, _ -> playerId }
    .flatMapLatest { playerId ->
        if (playerId == null) {
            flowOf<MyCountry>(MyCountry.None)
        } else {
            flow<MyCountry> {
                var player = playerRepository.observePlayer(playerId).first()
                if (player == null) {
                    emit(MyCountry.Pending)
                    val refreshed = playerRepository.refreshPlayer(playerId, force = false)
                    player = playerRepository.observePlayer(playerId).first()
                    if (player == null && refreshed is DataResult.Failure) {
                        emit(MyCountry.Failed)
                        return@flow
                    }
                }
                val code = player?.country?.trim()?.uppercase().orEmpty()
                val valid = code.length == CountryCodeLength && code.all { it in 'A'..'Z' }
                emit(if (valid) MyCountry.Known(code) else MyCountry.None)
            }
        }
    }
