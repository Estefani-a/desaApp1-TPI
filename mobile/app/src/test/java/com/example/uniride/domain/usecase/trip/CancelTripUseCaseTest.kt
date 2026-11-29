package com.example.uniride.domain.usecase.trip

import com.example.uniride.core.result.AppResult
import com.example.uniride.core.result.DataError
import com.example.uniride.domain.model.DomainFixtures.TRIP_ID
import com.example.uniride.fake.FakeTripRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** C4 Cancelar viaje (RF02): `POST /trips/{id}/cancel`, online only. */
class CancelTripUseCaseTest {

    private val repository = FakeTripRepository()

    @Test
    fun `cancelar le pide al repositorio cancelar ese viaje`() = runTest {
        val result = CancelTripUseCase(repository)(TRIP_ID)

        assertEquals(AppResult.Success(Unit), result)
        assertEquals(listOf(TRIP_ID), repository.cancelledTrips)
    }

    @Test
    fun `devuelve el error del repositorio sin lanzarlo`() = runTest {
        repository.cancelResult = AppResult.Failure(DataError.NO_CONNECTION)

        val result = CancelTripUseCase(repository)(TRIP_ID)

        assertEquals(AppResult.Failure(DataError.NO_CONNECTION), result)
    }
}
