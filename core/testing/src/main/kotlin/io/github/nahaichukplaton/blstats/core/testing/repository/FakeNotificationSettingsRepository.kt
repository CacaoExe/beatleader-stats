package io.github.nahaichukplaton.blstats.core.testing.repository

import io.github.nahaichukplaton.blstats.core.data.notification.NotificationBaselineStore
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettings
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.data.notification.PlayerBaseline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * [NotificationSettingsRepository] и [NotificationBaselineStore] в памяти. Как и настоящий, сбрасывает
 * отметки при смене главного переключателя.
 */
class FakeNotificationSettingsRepository(
    initial: NotificationSettings = NotificationSettings(),
) : NotificationSettingsRepository, NotificationBaselineStore {
    private val current = MutableStateFlow(initial)
    private var baselines: Map<String, PlayerBaseline> = emptyMap()

    override val settings: Flow<NotificationSettings> = current

    override suspend fun setEnabled(enabled: Boolean) {
        if (current.value.enabled != enabled) baselines = emptyMap()
        current.update { it.copy(enabled = enabled) }
    }

    override suspend fun setTypeEnabled(type: NotificationType, enabled: Boolean) {
        current.update { it.copy(types = if (enabled) it.types + type else it.types - type) }
    }

    override suspend fun load(): Map<String, PlayerBaseline> = baselines

    override suspend fun save(baselines: Map<String, PlayerBaseline>) {
        if (current.value.enabled) this.baselines = baselines
    }
}
