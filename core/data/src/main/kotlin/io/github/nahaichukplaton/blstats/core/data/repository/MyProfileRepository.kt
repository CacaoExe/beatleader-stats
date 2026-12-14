package io.github.nahaichukplaton.blstats.core.data.repository

import kotlinx.coroutines.flow.Flow

/** Закреплённый «мой профиль»: без входа в аккаунт, хранится только ID игрока на устройстве. */
interface MyProfileRepository {
    /** ID закреплённого игрока; `null`, если профиль не закреплён. */
    val myPlayerId: Flow<String?>

    /** Закрепляет игрока вместо прежнего. `null` или пустая строка — открепить. */
    suspend fun setMyPlayerId(playerId: String?)
}
