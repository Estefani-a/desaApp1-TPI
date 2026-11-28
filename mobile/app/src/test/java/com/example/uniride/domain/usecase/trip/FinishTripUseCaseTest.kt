package com.example.uniride.domain.usecase.trip

import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.DomainFixtures.TRIP_ID
import com.example.uniride.fake.FakeTripRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** C7 Finalizar viaje (RF02): `POST /trips/{id}/finish`, online only. */
class FinishTripUseCaseTest {

    private val repository = FakeTripRepository()

    @Test
    fun `finalizar le pide al repositorio finalizar ese viaje`() = runTest {
        val result = FinishTripUseCase(repository)(TRIP_ID)

        assertEquals(AppResult.Success(Unit), result)
        assertEquals(listOf(TRIP_ID), repository.finishedTrips)
    }

    @Test
    fun `devuelve el error del repositorio sin lanzarlo`() = runTest {
        repository.finishResult = AppResult.Failure(DataError.NO_CONNECTION)

        val result = FinishTripUseCase(repository)(TRIP_ID)

        assertEquals(AppResult.Failure(DataError.NO_CONNECTION), result)
    }
}
