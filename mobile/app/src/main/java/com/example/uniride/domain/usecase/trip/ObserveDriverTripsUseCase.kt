package com.example.uniride.domain.usecase.trip

import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.repository.ReservationRepository
import com.example.uniride.domain.repository.TripRepository
import com.example.uniride.domain.usecase.minuteTicks
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * C9 Mis viajes of the driver: every trip they published, from the phone (works offline). A trip
 * is upcoming while [Trip.isUpcomingAt], the same rule as the Inicio; everything else is history.
 * Each entry says how many requests wait for the driver's answer.
 */
class ObserveDriverTripsUseCase @Inject constructor(
    private val tripRepository: TripRepository,
    private val reservationRepository: ReservationRepository,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<MyTripsOverview> =
        combine(
            tripRepository.observeMyPublishedTrips(),
            tripRepository.observePendingTripIds(),
            reservationRepository.observePendingRequestCounts(),
            clock.minuteTicks(),
        ) { trips, pending, requests, _ ->
            val now = LocalDateTime.now(clock)
            trips
                .map { MyTripsEntry(
                        it,
                        reservationStatus = null,
                        isPendingSync = it.id in pending,
                        pendingRequests = requests[it.id] ?: 0,
                    ) }
                .split { it.trip.isUpcomingAt(now) }
        }.distinctUntilChanged()
}
