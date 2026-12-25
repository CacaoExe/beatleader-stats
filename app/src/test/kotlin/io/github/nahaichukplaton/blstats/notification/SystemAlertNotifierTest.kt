package io.github.nahaichukplaton.blstats.notification

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.AppLink
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationAlert
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SystemAlertNotifierTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val player = FollowedPlayer("1", "Bizzy825", avatarUrl = null, mutual = false)

    private fun alert(index: Int, type: NotificationType) =
        NotificationAlert(type, FollowedScore(SampleData.scores[index], player))

    @Test
    fun `starting the app creates no channels, so no permission prompt appears on first launch`() {
        assertTrue(manager.notificationChannels.isEmpty())
    }

    @Test
    fun `the first shown alert creates the channels`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        SystemAlertNotifier(context).show(listOf(alert(0, NotificationType.NewScore)), overflow = 0)

        val ids = manager.notificationChannels.map { it.id }.toSet()
        assertTrue(ids.containsAll(NotificationType.entries.map(NotificationChannels::id)))
        assertTrue(NotificationChannels.SUMMARY_CHANNEL in ids)
    }

    @Test
    fun `a burst makes one sound and the summary lives in its own channel`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        SystemAlertNotifier(context).show(
            listOf(alert(0, NotificationType.NewScore), alert(1, NotificationType.BeatenScore)),
            overflow = 0,
        )

        val shown = shadowOf(manager).allNotifications
        val summary = shown.single { it.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0 }
        val children = shown - summary
        assertEquals(2, children.size)
        assertEquals(NotificationChannels.SUMMARY_CHANNEL, summary.channelId)
        children.forEach {
            assertEquals(NotificationCompat.GROUP_ALERT_SUMMARY, it.groupAlertBehavior)
        }
    }

    /** Новый скор с заданным id: в примерах всего пять скоров, а пачки тут больше. */
    private fun alertWithId(id: Long) =
        NotificationAlert(NotificationType.NewScore, FollowedScore(SampleData.scores[0].copy(id = id), player))

    private fun show(vararg ids: Long, overflow: Int = 0) =
        SystemAlertNotifier(context).show(ids.map(::alertWithId), overflow)

    private fun summaryText(): String {
        val summary = shadowOf(manager).allNotifications
            .single { it.flags and Notification.FLAG_GROUP_SUMMARY != 0 }
        return summary.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
    }

    /** Смахнуть уведомление скора [id], как пользователь. */
    private fun swipeAway(id: Long) = manager.cancel("score", id.hashCode())

    @Test
    fun `the summary counts the earlier notifications of the group, not only the latest batch`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        show(1, 2, 3, 4, 5)
        show(6, 7)

        assertEquals(7, shadowOf(manager).allNotifications.count { it.group == NotificationChannels.GROUP_KEY } - 1)
        assertEquals("7 updates from people you follow", summaryText())
    }

    @Test
    fun `swiped away notifications leave the summary count`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        show(1, 2, 3, 4, 5)
        listOf(1L, 2L, 3L).forEach(::swipeAway)
        show(6)

        assertEquals("3 updates from people you follow", summaryText())
    }

    @Test
    fun `an alert shown again is counted once`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        show(1, 2)
        show(2, 3)

        assertEquals("3 updates from people you follow", summaryText())
    }

    @Test
    fun `the overflow of the latest check is still reported next to the count of the group`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        show(1, 2, 3, 4, 5)
        show(6, 7, overflow = 4)

        assertEquals("7 updates from people you follow and 4 more", summaryText())
    }

    @Test
    fun `without the notification permission nothing is shown on Android 13 and later`() {
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        show(1, 2)

        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }

    @Test
    fun `with the notifications of the app switched off nothing is shown`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(manager).setNotificationsEnabled(false)

        show(1, 2)

        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }

    @Test
    fun `with the permission and the notifications on the alerts and the summary are shown`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        show(1, 2)

        assertEquals(3, shadowOf(manager).allNotifications.size)
    }

    @Test
    fun `tapping a score notification opens exactly that score`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        show(41, 42)

        listOf(41L, 42L).forEach { id ->
            val tapped = shadowOf(shadowOf(manager).getNotification("score", id.hashCode()).contentIntent).savedIntent
            assertEquals(AppLink.ScoreDetails(id), AppLink.from(tapped))
        }
    }

    @Test
    fun `two score notifications do not share a pending intent, so one does not overwrite the other`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        show(41, 42)

        val first = shadowOf(manager).getNotification("score", 41L.hashCode()).contentIntent
        val second = shadowOf(manager).getNotification("score", 42L.hashCode()).contentIntent
        assertNotEquals(first, second)
        // Первое всё ещё ведёт на свой скор после того, как создано второе.
        assertEquals(AppLink.ScoreDetails(41), AppLink.from(shadowOf(first).savedIntent))
    }

    private fun reminder(): Notification? = shadowOf(manager).allNotifications.singleOrNull()

    @Test
    fun `the profile reminder has its own channel and opens the player search`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        SystemAlertNotifier(context).showProfileReminder()

        val shown = requireNotNull(reminder())
        assertEquals("Pin your profile", shown.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(
            "Without it, you get no alerts about the players you follow.",
            shown.extras.getCharSequence(Notification.EXTRA_TEXT).toString(),
        )
        assertEquals(NotificationChannels.REMINDER_CHANNEL, shown.channelId)
        val channel = manager.getNotificationChannel(NotificationChannels.REMINDER_CHANNEL)
        assertEquals("Reminders", channel.name.toString())
        // Не в группе «Followed players»: она про скоры.
        assertNull(channel.group)
        assertEquals(AppLink.FindPlayer, AppLink.from(shadowOf(shown.contentIntent).savedIntent))
    }

    @Test
    fun `cancelling the reminder leaves the score notifications`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        show(1)
        val notifier = SystemAlertNotifier(context)
        notifier.showProfileReminder()
        assertEquals(3, shadowOf(manager).allNotifications.size)

        notifier.cancelProfileReminder()

        assertEquals(2, shadowOf(manager).allNotifications.size)
        assertTrue(shadowOf(manager).allNotifications.none { it.channelId == NotificationChannels.REMINDER_CHANNEL })
    }

    @Test
    fun `the reminder is not counted in the summary of the scores`() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        SystemAlertNotifier(context).showProfileReminder()

        show(1, 2)

        assertEquals("2 updates from people you follow", summaryText())
    }

    @Test
    fun `the reminder can be shown only with the permission, the notifications and its channel on`() {
        val notifier = SystemAlertNotifier(context)
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(notifier.canShowProfileReminder())
        notifier.showProfileReminder()
        assertNull(reminder())

        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(notifier.canShowProfileReminder())
        // Проверка каналов не создаёт.
        assertTrue(manager.notificationChannels.isEmpty())

        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(notifier.canShowProfileReminder())

        shadowOf(manager).setNotificationsEnabled(true)
        manager.createNotificationChannel(
            NotificationChannel(
                NotificationChannels.REMINDER_CHANNEL,
                "Reminders",
                NotificationManager.IMPORTANCE_NONE,
            ),
        )
        assertFalse(notifier.canShowProfileReminder())
    }

    @Test
    fun `ensuring the channels twice is harmless`() {
        NotificationChannels.ensureCreated(context as Context)
        NotificationChannels.ensureCreated(context)

        assertEquals(NotificationType.entries.size + 2, manager.notificationChannels.size)
    }
}
