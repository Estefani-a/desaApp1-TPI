package com.example.uniride.domain.usecase

import com.example.uniride.fake.virtualClock
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.test.runTest

class MinuteTicksTest {

    @Test
    fun `emite al empezar y despues cada minuto del reloj`() = runTest {
        val clock = virtualClock(Instant.parse("2026-11-20T21:00:00Z"))
        val seen = mutableListOf<Instant>()

        clock.minuteTicks().take(3).collect { seen += clock.instant() }

        assertEquals(
            listOf(
                Instant.parse("2026-11-20T21:00:00Z"),
                Instant.parse("2026-11-20T21:01:00Z"),
                Instant.parse("2026-11-20T21:02:00Z"),
            ),
            seen,
        )
    }

    @Test
    fun `si empieza a mitad de un minuto el siguiente tick es al comenzar el minuto`() = runTest {
        val clock = virtualClock(Instant.parse("2026-11-20T21:00:45Z"))
        val seen = mutableListOf<Instant>()

        clock.minuteTicks().take(2).collect { seen += clock.instant() }

        assertEquals(
            listOf(Instant.parse("2026-11-20T21:00:45Z"), Instant.parse("2026-11-20T21:01:00Z")),
            seen,
        )
    }
}
