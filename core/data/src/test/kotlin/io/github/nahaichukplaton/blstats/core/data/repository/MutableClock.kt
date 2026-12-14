package io.github.nahaichukplaton.blstats.core.data.repository

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration

/** Часы, которые тест двигает сам. */
internal class MutableClock(private var now: Instant = Instant.parse("2026-01-01T12:00:00Z")) : Clock() {
    fun advance(duration: Duration) {
        now = now.plusMillis(duration.inWholeMilliseconds)
    }

    override fun getZone(): ZoneId = ZoneId.of("UTC")

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now
}
