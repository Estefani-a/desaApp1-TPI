package com.example.uniride.domain.usecase.trip

import com.example.uniride.core.result.AppResult
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.repository.ReservationRepository
import com.example.uniride.domain.repository.TripRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Brings the trips of the user from the server (C1: on open and when the connection returns) and
 * the requests of the trips they drive that are still open, so the lists can say which ones have
 * requests waiting. The first error wins, but a failing trip does not stop the others.
 */
class RefreshMyTripsUseCase @Inject constructor(
    private val tripRepository: TripRepository,
    private val reservationRepository: ReservationRepository,
) {
    suspend operator fun invoke(): AppResult<Unit> {
        val trips = tripRepository.refreshMyTrips()
        if (trips is AppResult.Failure) return trips
        val open = tripRepository.observeMyPublishedTrips().first()
            .filter { it.status == TripStatus.ABIERTO || it.status == TripStatus.COMPLETO }
        var firstError: AppResult.Failure? = null
        for (trip in open) {
            val result = reservationRepository.refreshTripReservations(trip.id)
            if (result is AppResult.Failure && firstError == null) firstError = result
        }
        return firstError ?: trips
    }
}
