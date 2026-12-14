package io.github.nahaichukplaton.blstats.core.data.notification

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class NotificationModule {
    @Binds
    @Singleton
    abstract fun bindSettings(repository: DataStoreNotificationSettingsRepository): NotificationSettingsRepository

    @Binds
    @Singleton
    abstract fun bindBaselines(store: DataStoreNotificationBaselineStore): NotificationBaselineStore

    @Binds
    @Singleton
    abstract fun bindHistory(repository: RoomNotificationHistoryRepository): NotificationHistoryRepository

    companion object {
        @Provides
        fun provideDetector(): NotificationDetector = NotificationDetector()
    }
}
