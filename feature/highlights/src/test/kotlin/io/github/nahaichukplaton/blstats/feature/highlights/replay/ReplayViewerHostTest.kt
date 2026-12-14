package io.github.nahaichukplaton.blstats.feature.highlights.replay

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReplayViewerHostTest {
    @Test
    fun `viewer stays in the app on its current domain`() {
        assertTrue(isReplayViewerHost("replay.beatleader.com"))
    }

    @Test
    fun `viewer stays in the app on the old domain that redirects to the current one`() {
        assertTrue(isReplayViewerHost("replay.beatleader.xyz"))
    }

    @Test
    fun `other BeatLeader pages stay in the app too`() {
        assertTrue(isReplayViewerHost("beatleader.com"))
        assertTrue(isReplayViewerHost("api.beatleader.com"))
    }

    @Test
    fun `host is compared without regard to case`() {
        assertTrue(isReplayViewerHost("Replay.BeatLeader.com"))
    }

    @Test
    fun `other sites open in the browser`() {
        assertFalse(isReplayViewerHost("beatsaver.com"))
        assertFalse(isReplayViewerHost("github.com"))
        assertFalse(isReplayViewerHost(null))
    }

    @Test
    fun `lookalike domains are not trusted`() {
        assertFalse(isReplayViewerHost("notbeatleader.com"))
        assertFalse(isReplayViewerHost("beatleader.com.example.org"))
    }

    @Test
    fun `only web links leave the viewer`() {
        assertTrue(isWebLink("https://github.com/x"))
        assertTrue(isWebLink("http://example.org"))
        assertTrue(isWebLink("HTTPS://example.org"))
        assertFalse(isWebLink("intent://scan/#Intent;scheme=zxing;end"))
        assertFalse(isWebLink("market://details?id=a.b"))
        assertFalse(isWebLink("javascript:alert(1)"))
    }
}
