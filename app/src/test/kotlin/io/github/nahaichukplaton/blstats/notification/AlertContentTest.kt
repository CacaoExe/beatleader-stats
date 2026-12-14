package io.github.nahaichukplaton.blstats.notification

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.core.data.model.FollowedScore
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationAlert
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class AlertContentTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val base = SampleData.scores[0].copy(
        accuracy = 0.9612,
        pp = 612.4,
        difficulty = MapDifficulty(Difficulty.ExpertPlus, "Standard", stars = 10.2, ranked = true),
    ).let { it.copy(map = it.map.copy(name = "Song")) }
    private val followed = FollowedScore(base, FollowedPlayer("1", "Bizzy825", avatarUrl = null, mutual = false))

    private fun content(alert: NotificationAlert) = alert.content(resources, Locale.US)

    @Test
    fun `a ranked score shows accuracy and pp`() {
        assertEquals(
            "Bizzy825 set 96.12% (612 pp) on Song [Expert+]",
            content(NotificationAlert(NotificationType.NewScore, followed)).text,
        )
    }

    @Test
    fun `an unranked score has no pp`() {
        val unranked = followed.copy(
            score = base.copy(pp = 0.0, difficulty = MapDifficulty(Difficulty.Hard, "Standard", null, ranked = false)),
        )

        assertEquals(
            "Bizzy825 set 96.12% on Song [Hard]",
            content(NotificationAlert(NotificationType.NewScore, unranked)).text,
        )
    }

    @Test
    fun `a beaten score compares both accuracies`() {
        val mine = base.copy(id = 2, accuracy = 0.948)

        val content = content(NotificationAlert(NotificationType.BeatenScore, followed, mine))

        assertEquals("Bizzy825 beat your score on Song [Expert+]: 96.12% vs 94.80%", content.text)
    }

    @Test
    fun `a top pp play says so`() {
        assertEquals(
            "Bizzy825 set a new top PP play: 96.12% (612 pp) on Song [Expert+]",
            content(NotificationAlert(NotificationType.TopPpPlay, followed)).text,
        )
    }
}
