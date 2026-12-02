package com.example.uniride.domain.usecase.trip

import com.example.uniride.core.result.AppResult
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.repository.TripRepository
import javax.inject.Inject

/**
 * The driver finishes a trip (RF02, C7): `POST /trips/{id}/finish`. Online only, because the
 * server decides if the change is valid; without connection it returns the error and nothing
 * changes. The server answers 200 again if the trip was already finished.
 */
class FinishTripUseCase @Inject constructor(
    private val tripRepository: TripRepository,
) {
    suspend operator fun invoke(tripId: TripId): AppResult<Unit> = tripRepository.finish(tripId)
}
