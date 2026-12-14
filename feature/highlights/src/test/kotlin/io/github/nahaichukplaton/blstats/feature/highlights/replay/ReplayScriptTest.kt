package io.github.nahaichukplaton.blstats.feature.highlights.replay

import io.github.nahaichukplaton.blstats.feature.highlights.ReplayPhase
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class ReplayScriptTest {
    @Test
    fun `stop time is passed to the page in seconds`() {
        assertTrue("var stopAt = 123.5;" in ReplayScript.control(stopAt = 123_500.milliseconds))
    }

    @Test
    fun `whole seconds keep a decimal point`() {
        assertTrue("var stopAt = 22.0;" in ReplayScript.control(stopAt = 22.seconds))
    }

    @Test
    fun `control script reports to the host bridge`() {
        val script = ReplayScript.control(stopAt = 22.seconds)

        assertTrue("${ReplayScript.BRIDGE_NAME}.onStarted()" in script)
        assertTrue("${ReplayScript.BRIDGE_NAME}.onWindowEnded()" in script)
    }

    @Test
    fun `full phase builds a script without a stop`() {
        assertTrue("var stopAt = null;" in ReplayScript.forPhase(ReplayPhase.Full, 22.seconds))
    }

    @Test
    fun `other phases stop at the end of the window`() {
        listOf(ReplayPhase.Loading, ReplayPhase.Playing, ReplayPhase.WindowEnded).forEach {
            assertTrue("var stopAt = 22.0;" in ReplayScript.forPhase(it, 22.seconds))
        }
    }

    @Test
    fun `no stop time means no stop in the page`() {
        assertTrue("var stopAt = null;" in ReplayScript.control(stopAt = null))
    }
}
