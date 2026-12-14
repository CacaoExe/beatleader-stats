package io.github.nahaichukplaton.blstats.background

import android.content.Context
import androidx.work.WorkManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.core.data.background.BackgroundCheckStatus
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetPinner
import io.github.nahaichukplaton.blstats.notification.AlertNotifier
import io.github.nahaichukplaton.blstats.notification.SystemAlertNotifier
import io.github.nahaichukplaton.blstats.widget.CoilWidgetImageSource
import io.github.nahaichukplaton.blstats.widget.CompareWidgetConfigStore
import io.github.nahaichukplaton.blstats.widget.DataStoreCompareWidgetConfigStore
import io.github.nahaichukplaton.blstats.widget.DataStoreWidgetConfigStore
import io.github.nahaichukplaton.blstats.widget.GlanceWidgetController
import io.github.nahaichukplaton.blstats.widget.SystemWidgetPinner
import io.github.nahaichukplaton.blstats.widget.SystemWidgetSizeSource
import io.github.nahaichukplaton.blstats.widget.WidgetConfigStore
import io.github.nahaichukplaton.blstats.widget.WidgetController
import io.github.nahaichukplaton.blstats.widget.WidgetImageSource
import io.github.nahaichukplaton.blstats.widget.WidgetSizeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Qualifier

/** Dispatcher для фоновой проверки; в тестах подменяется. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BackgroundDispatcher

@Module
@InstallIn(SingletonComponent::class)
@Suppress("TooManyFunctions") // По одной @Binds-функции на привязку.
internal abstract class BackgroundModule {
    @Binds
    abstract fun bindNotifier(notifier: SystemAlertNotifier): AlertNotifier

    @Binds
    abstract fun bindWidgetController(controller: GlanceWidgetController): WidgetController

    @Binds
    abstract fun bindWidgetSizeSource(source: SystemWidgetSizeSource): WidgetSizeSource

    @Binds
    abstract fun bindWidgetPinner(pinner: SystemWidgetPinner): WidgetPinner

    @Binds
    abstract fun bindCheckRequester(scheduler: WorkScheduler): CheckRequester

    @Binds
    abstract fun bindWidgetImageSource(source: CoilWidgetImageSource): WidgetImageSource

    @Binds
    abstract fun bindWidgetConfigStore(store: DataStoreWidgetConfigStore): WidgetConfigStore

    @Binds
    abstract fun bindCompareWidgetConfigStore(store: DataStoreCompareWidgetConfigStore): CompareWidgetConfigStore

    @Binds
    abstract fun bindCheckLog(log: DataStoreBackgroundCheckLog): BackgroundCheckLog

    @Binds
    abstract fun bindBackgroundLog(log: AndroidBackgroundLog): BackgroundLog

    @Binds
    abstract fun bindCheckStatus(log: DataStoreBackgroundCheckLog): BackgroundCheckStatus

    companion object {
        @Provides
        @BackgroundDispatcher
        fun provideDispatcher(): CoroutineDispatcher = Dispatchers.IO

        @Provides
        fun provideWorkManager(@ApplicationContext context: Context): WorkManager = WorkManager.getInstance(context)
    }
}
