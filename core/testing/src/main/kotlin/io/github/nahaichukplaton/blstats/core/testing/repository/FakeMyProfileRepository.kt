package io.github.nahaichukplaton.blstats.core.testing.repository

import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** [MyProfileRepository] в памяти. Ведёт себя как настоящий: обрезает пробелы, пустой ID открепляет. */
class FakeMyProfileRepository(initialPlayerId: String? = null) : MyProfileRepository {
    private val playerId = MutableStateFlow(initialPlayerId)

    override val myPlayerId: Flow<String?> = playerId

    override suspend fun setMyPlayerId(playerId: String?) {
        this.playerId.value = playerId?.trim()?.takeIf { it.isNotEmpty() }
    }
}
