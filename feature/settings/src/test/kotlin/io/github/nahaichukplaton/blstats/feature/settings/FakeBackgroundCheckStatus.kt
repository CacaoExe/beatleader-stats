package io.github.nahaichukplaton.blstats.feature.settings

import io.github.nahaichukplaton.blstats.core.data.background.BackgroundCheckStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant

class FakeBackgroundCheckStatus(lastCheck: Instant? = null) : BackgroundCheckStatus {
    val last = MutableStateFlow(lastCheck)

    override val lastCheckAt: Flow<Instant?> = last
}
