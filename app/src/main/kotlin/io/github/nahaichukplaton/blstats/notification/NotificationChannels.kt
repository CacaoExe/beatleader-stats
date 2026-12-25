package io.github.nahaichukplaton.blstats.notification

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import androidx.annotation.StringRes
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType

/**
 * Каналы уведомлений: по одному на вид, чтобы пользователь мог отключить каждый в системных настройках.
 * Все они лежат в одной группе каналов, а сами уведомления собираются в одну группу [GROUP_KEY].
 * Напоминания приложения ([REMINDER_CHANNEL]) к подпискам не относятся, поэтому их канал вне группы.
 */
internal object NotificationChannels {
    const val GROUP_KEY = "io.github.nahaichukplaton.blstats.FOLLOWED_ACTIVITY"
    private const val CHANNEL_GROUP_ID = "followed_activity"

    /**
     * Сводка в своём канале: выключенный вид не прячет сводку остальных. Канал со звуком, потому что при
     * `GROUP_ALERT_SUMMARY` звучит только сводка.
     */
    const val SUMMARY_CHANNEL = "summary"

    /** Напоминания самого приложения, например закрепить профиль. */
    const val REMINDER_CHANNEL = "reminders"

    fun id(type: NotificationType): String = when (type) {
        NotificationType.NewScore -> "new_score"
        NotificationType.BeatenScore -> "beaten_score"
        NotificationType.TopPpPlay -> "top_pp_play"
    }

    @StringRes
    private fun nameRes(type: NotificationType): Int = when (type) {
        NotificationType.NewScore -> R.string.notification_channel_new_score
        NotificationType.BeatenScore -> R.string.notification_channel_beaten_score
        NotificationType.TopPpPlay -> R.string.notification_channel_top_pp_play
    }

    /** Создаёт группу и каналы; повторный вызов ничего не меняет. */
    fun ensureCreated(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannelGroup(
            NotificationChannelGroup(CHANNEL_GROUP_ID, context.getString(R.string.notification_channel_group)),
        )
        NotificationType.entries.forEach { type ->
            val channel = NotificationChannel(
                id(type),
                context.getString(nameRes(type)),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            channel.group = CHANNEL_GROUP_ID
            manager.createNotificationChannel(channel)
        }
        manager.createNotificationChannel(
            NotificationChannel(
                SUMMARY_CHANNEL,
                context.getString(R.string.notification_channel_summary),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).also { it.group = CHANNEL_GROUP_ID },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                REMINDER_CHANNEL,
                context.getString(R.string.notification_channel_reminders),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
    }
}
