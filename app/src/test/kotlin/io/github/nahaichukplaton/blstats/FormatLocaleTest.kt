package io.github.nahaichukplaton.blstats

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.widget.WidgetState
import io.github.nahaichukplaton.blstats.widget.widgetState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** На телефоне с неанглийской локалью (здесь украинской) числа всё равно выглядят как в приложении. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "uk")
class FormatLocaleTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `the format locale is English whatever the system locale is`() {
        assertEquals("uk", context.resources.configuration.locales[0].language)
        assertEquals("en", context.formatLocale().language)
    }

    @Test
    fun `the widget numbers use English separators`() {
        val player = SampleData.alice.copy(
            pp = 9031.05,
            rank = 8859,
            stats = SampleData.alice.stats?.copy(lastWeekPp = 9006.73, lastWeekRank = 8900),
        )

        val state = widgetState(player.id, player, context.formatLocale()) as WidgetState.Profile

        assertEquals("9,031.05", state.pp)
        assertEquals("#8,859", state.rank)
        assertEquals("+24.32", state.ppChange?.text)
    }
}
