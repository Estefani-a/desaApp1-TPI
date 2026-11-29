package com.example.uniride.domain.usecase.trip

import com.example.uniride.core.result.AppResult
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.repository.TripRepository
import javax.inject.Inject

/**
 * The driver cancels a trip (RF02, C4): `POST /trips/{id}/cancel`. Online only, because the
 * server decides if the change is valid and cancels the active reservations with it; without
 * connection it returns the error and nothing changes. The server answers 200 again if the trip
 * was already cancelled.
 */
class CancelTripUseCase @Inject constructor(
    private val tripRepository: TripRepository,
) {
    suspend operator fun invoke(tripId: TripId): AppResult<Unit> = tripRepository.cancel(tripId)
}
