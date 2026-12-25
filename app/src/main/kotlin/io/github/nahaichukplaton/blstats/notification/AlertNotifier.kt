package io.github.nahaichukplaton.blstats.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.nahaichukplaton.blstats.AppLink
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationAlert
import io.github.nahaichukplaton.blstats.formatLocale
import javax.inject.Inject

/** Показывает уведомления; в тестах подменяется. */
interface AlertNotifier {
    /**
     * Показывает [alerts] отдельными уведомлениями в одной группе и сводку к ним.
     * [overflow] — сколько уведомлений не поместилось в лимит; о них говорит сводка.
     */
    fun show(alerts: List<NotificationAlert>, overflow: Int)

    /** Создаёт каналы уведомлений. Зовётся, когда пользователь включил уведомления, но не при запуске приложения. */
    fun ensureChannels()

    /** Покажет ли система напоминание закрепить профиль: есть разрешение, а уведомления и канал не выключены. */
    fun canShowProfileReminder(): Boolean

    /** Напоминание закрепить профиль; повторное заменяет прежнее. Нажатие открывает поиск игрока. */
    fun showProfileReminder()

    /** Убирает напоминание из шторки, если оно там есть. */
    fun cancelProfileReminder()
}

internal class SystemAlertNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) : AlertNotifier {
    override fun ensureChannels() = NotificationChannels.ensureCreated(context)

    // Разрешение проверяется в canNotify() выше по коду.
    @SuppressLint("MissingPermission")
    override fun show(alerts: List<NotificationAlert>, overflow: Int) {
        if (alerts.isEmpty() || !canNotify()) return
        NotificationChannels.ensureCreated(context)
        val manager = NotificationManagerCompat.from(context)
        val locale = context.formatLocale()
        val shownIds = alerts.map { it.followed.score.id.hashCode() }
        alerts.forEach { alert ->
            val content = alert.content(context.resources, locale)
            val scoreId = alert.followed.score.id
            val notification = NotificationCompat.Builder(context, NotificationChannels.id(alert.type))
                .setSmallIcon(R.drawable.ic_stat_notification)
                .setContentTitle(content.title)
                .setContentText(content.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(content.text))
                .setGroup(NotificationChannels.GROUP_KEY)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
                .setContentIntent(openApp(requestCode = scoreId.hashCode(), AppLink.scoreIntent(context, scoreId)))
                .setAutoCancel(true)
                .build()
            manager.notify(TAG_SCORE, scoreId.hashCode(), notification)
        }
        val summary = NotificationCompat.Builder(context, NotificationChannels.SUMMARY_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(summaryText(groupSize(shownIds), overflow))
            .setGroup(NotificationChannels.GROUP_KEY)
            .setGroupSummary(true)
            .setContentIntent(openApp(SUMMARY_ID, launchIntent()))
            .setAutoCancel(true)
            .build()
        manager.notify(TAG_SUMMARY, SUMMARY_ID, summary)
    }

    override fun canShowProfileReminder(): Boolean {
        // Канала ещё нет — он создастся при показе включённым.
        val importance = NotificationManagerCompat.from(context)
            .getNotificationChannelCompat(NotificationChannels.REMINDER_CHANNEL)?.importance
        return canNotify() && importance != NotificationManagerCompat.IMPORTANCE_NONE
    }

    // Разрешение проверяется в canNotify() выше по коду.
    @SuppressLint("MissingPermission")
    override fun showProfileReminder() {
        if (!canNotify()) return
        NotificationChannels.ensureCreated(context)
        val text = context.getString(R.string.notification_text_pin_profile)
        val notification = NotificationCompat.Builder(context, NotificationChannels.REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(context.getString(R.string.notification_title_pin_profile))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp(REMINDER_ID, AppLink.findPlayerIntent(context)))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(TAG_REMINDER, REMINDER_ID, notification)
    }

    override fun cancelProfileReminder() = NotificationManagerCompat.from(context).cancel(TAG_REMINDER, REMINDER_ID)

    /**
     * Сколько уведомлений скоров сейчас в группе: те, что ещё в шторке, и только что показанные. `notify()`
     * асинхронен (новое может не успеть в список), а обновлённое бывает и там, и там, поэтому считаем по id.
     */
    private fun groupSize(shownIds: List<Int>): Int {
        // Сбой службы уведомлений не должен лишать сводки: тогда считаем только текущую пачку.
        val active = runCatching {
            NotificationManagerCompat.from(context).activeNotifications
                .filter { it.tag == TAG_SCORE && it.notification.group == NotificationChannels.GROUP_KEY }
                .map { it.id }
        }.onFailure { Log.w(LOG_TAG, "reading the active notifications failed", it) }.getOrDefault(emptyList())
        return (active + shownIds).toSet().size
    }

    private fun summaryText(shown: Int, overflow: Int): String =
        if (overflow > 0) {
            context.resources.getQuantityString(R.plurals.notification_summary_more, overflow, shown, overflow)
        } else {
            context.resources.getQuantityString(R.plurals.notification_summary, shown, shown)
        }

    private fun canNotify(): Boolean {
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permitted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun launchIntent(): Intent? = context.packageManager.getLaunchIntentForPackage(context.packageName)

    private fun openApp(requestCode: Int, intent: Intent?): PendingIntent? =
        intent?.let {
            PendingIntent.getActivity(context, requestCode, it, FLAGS)
        }

    private companion object {
        const val LOG_TAG = "AlertNotifier"
        const val TAG_SCORE = "score"
        const val TAG_SUMMARY = "summary"
        const val TAG_REMINDER = "reminder"
        const val SUMMARY_ID = 1
        const val REMINDER_ID = 2
        const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    }
}
