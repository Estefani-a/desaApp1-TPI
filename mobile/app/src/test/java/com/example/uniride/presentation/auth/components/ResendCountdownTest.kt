package com.example.uniride.presentation.auth.components

import com.example.uniride.domain.validation.PasswordPolicy
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResendCountdownTest {

    @Test
    fun `cuenta de 60 a 0 en segundos de tiempo virtual y se puede reiniciar`() = runTest {
        val countdown = ResendCountdown(backgroundScope)
        assertEquals(0, countdown.secondsLeft.value)

        countdown.start()
        testScheduler.runCurrent()
        assertEquals(60, countdown.secondsLeft.value)

        testScheduler.advanceTimeBy(30_000)
        testScheduler.runCurrent()
        assertEquals(30, countdown.secondsLeft.value)

        testScheduler.advanceTimeBy(30_000)
        testScheduler.runCurrent()
        assertEquals(0, countdown.secondsLeft.value)

        countdown.start()
        assertEquals(60, countdown.secondsLeft.value)
    }

    @Test
    fun `formatea minutos y segundos como en el mockup`() {
        assertEquals("0:59", formatCountdown(59))
        assertEquals("1:00", formatCountdown(60))
        assertEquals("0:05", formatCountdown(5))
    }

    @Test
    fun `las reglas de la checklist siguen a PasswordPolicy`() {
        assertTrue(metPasswordRequirements("").isEmpty())
        assertEquals(setOf(PasswordRequirement.LETTER), metPasswordRequirements("abc"))
        val valid = "Clave1234"
        assertTrue(PasswordPolicy.validate(valid) is com.example.uniride.domain.validation.PasswordValidationResult.Valid)
        assertEquals(PasswordRequirement.entries.toSet(), metPasswordRequirements(valid))
    }
}
