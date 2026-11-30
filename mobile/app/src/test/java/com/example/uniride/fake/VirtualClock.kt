package com.example.uniride.fake

import kotlinx.coroutines.test.TestScope
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Zone of the API, as in the real app. */
val BuenosAires: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")

/**
 * A clock that follows the virtual time of a test: it starts at [start] and moves when the test
 * advances time (`advanceTimeBy`, `delay`), so the flows that tick with the clock can be tested
 * without waiting.
 */
fun TestScope.virtualClock(start: Instant, zone: ZoneId = BuenosAires): Clock = object : Clock() {
    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = this@virtualClock.virtualClock(start, zone)

    override fun instant(): Instant = start.plusMillis(testScheduler.currentTime)
}
