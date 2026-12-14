package io.github.nahaichukplaton.blstats.widget

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Настройки виджетов сравнения по `appWidgetId` и «ожидающая» настройка нового виджета. Живут отдельно от виджета
 * профиля: свой префикс ключей и свои ключи ожидающей настройки, поэтому первая отрисовка виджета профиля не
 * заберёт настройку сравнения и наоборот. Смысл методов тот же, что у [WidgetConfigStore].
 */
interface CompareWidgetConfigStore : ConfigStorage<CompareWidgetConfig>

/** [CompareWidgetConfigStore] в общем `DataStore<Preferences>`: всё делает [PrefixedConfigStorage]. */
@Singleton
internal class DataStoreCompareWidgetConfigStore private constructor(
    storage: ConfigStorage<CompareWidgetConfig>,
) : CompareWidgetConfigStore, ConfigStorage<CompareWidgetConfig> by storage {
    @Inject
    constructor(dataStore: DataStore<Preferences>, clock: Clock) : this(
        PrefixedConfigStorage(
            dataStore = dataStore,
            clock = clock,
            prefix = "compare_widget_config_",
            pendingKeyName = "compare_widget_pending_config",
            pendingAtKeyName = "compare_widget_pending_at",
            serializer = CompareWidgetConfig.serializer(),
            default = ::CompareWidgetConfig,
            sanitize = CompareWidgetConfig::sanitized,
            pendingTtl = WidgetConfigStore.PENDING_TTL,
        ),
    )
}
