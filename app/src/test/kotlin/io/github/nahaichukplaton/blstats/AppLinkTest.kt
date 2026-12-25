package io.github.nahaichukplaton.blstats

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppLinkTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `a score intent round trips`() {
        val intent = AppLink.scoreIntent(context, scoreId = 1234567890123)

        assertEquals(AppLink.ScoreDetails(1234567890123), AppLink.from(intent))
        assertNotNull(intent.component)
    }

    @Test
    fun `intents for different scores do not collapse into one pending intent`() {
        assertEquals(false, AppLink.scoreIntent(context, 1).filterEquals(AppLink.scoreIntent(context, 2)))
    }

    @Test
    fun `a normal launch has no link`() {
        assertNull(AppLink.from(Intent(Intent.ACTION_MAIN)))
        assertNull(AppLink.from(null))
    }

    @Test
    fun `unknown or broken links are ignored`() {
        assertNull(AppLink.from(Intent().setData(Uri.parse("https://score/12"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://leaderboard/12"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://score/abc"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://score/-1"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://score/0"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://score/1/2"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://score"))))
    }

    @Test
    fun `a player intent round trips`() {
        val intent = AppLink.playerIntent(context, "76561198000000001")

        assertEquals(AppLink.PlayerProfile("76561198000000001"), AppLink.from(intent))
        assertNotNull(intent.component)
        assertEquals(false, intent.filterEquals(AppLink.playerIntent(context, "76561198000000002")))
    }

    @Test
    fun `broken player links are ignored`() {
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://player"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://player/abc"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://player/12/34"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://player/-5"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://player/12a"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://player/" + "1".repeat(21)))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("https://player/12"))))
    }

    @Test
    fun `a find player intent round trips`() {
        val intent = AppLink.findPlayerIntent(context)

        assertEquals(AppLink.FindPlayer, AppLink.from(intent))
        assertNotNull(intent.component)
        assertEquals(AppLink.FindPlayer, AppLink.from(Intent().setData(Uri.parse("blstats://search"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://search/12"))))
    }

    @Test
    fun `a compare intent round trips`() {
        val intent = AppLink.compareIntent(context, "76561198000000001", "76561198000000002")

        assertEquals(AppLink.Comparison("76561198000000001", "76561198000000002"), AppLink.from(intent))
        assertNotNull(intent.component)
        val swapped = AppLink.compareIntent(context, "76561198000000002", "76561198000000001")
        assertEquals(false, intent.filterEquals(swapped))
    }

    @Test
    fun `broken compare links are ignored`() {
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://compare"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://compare/12"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://compare/12/abc"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("blstats://compare/12/34/56"))))
        assertNull(AppLink.from(Intent().setData(Uri.parse("https://compare/12/34"))))
    }
}
