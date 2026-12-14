package io.github.nahaichukplaton.blstats.core.testing.repository

import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparisonRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** [PinnedComparisonRepository] в памяти с теми же правилами, что и у DataStore-реализации. */
class FakePinnedComparisonRepository(initial: PinnedComparison? = null) : PinnedComparisonRepository {
    private val current = MutableStateFlow(initial)

    override val pinned: Flow<PinnedComparison?> = current

    override suspend fun pin(playerAId: String, playerBId: String) {
        val playerA = playerAId.trim()
        val playerB = playerBId.trim()
        if (playerA.isEmpty() || playerB.isEmpty() || playerA == playerB) return
        current.value = PinnedComparison(playerA, playerB)
    }

    override suspend fun unpin() {
        current.value = null
    }
}
