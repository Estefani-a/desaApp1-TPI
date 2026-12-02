package com.example.uniride.domain.usecase.trip

import com.example.uniride.domain.model.Reservation
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.repository.ReservationRepository
import com.example.uniride.domain.repository.TripRepository
import com.example.uniride.domain.usecase.minuteTicks
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * B10 Mis viajes of the passenger: the trips where they asked for a seat, from the phone (works
 * offline). A trip is upcoming while the reservation is pending or accepted and [Trip.isUpcomingAt];
 * everything else is history. With several reservations on
 * the same trip (cancelled and asked again) the newest one counts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ObservePassengerTripsUseCase @Inject constructor(
    private val tripRepository: TripRepository,
    private val reservationRepository: ReservationRepository,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<MyTripsOverview> =
        reservationRepository.observeMyReservations().flatMapLatest { reservations ->
            // One reservation per trip: the active one or, if none, the newest, whatever the order of the list
            val latest = reservations.groupBy { it.tripId }.values.mapNotNull { Reservation.currentOf(it) }
            if (latest.isEmpty()) {
                flowOf(MyTripsOverview())
            } else {
                val withTrips = combine(latest.map { tripRepository.observeTrip(it.tripId) }) { trips ->
                    latest.zip(trips.toList()).mapNotNull { (reservation, trip) -> trip?.let { it to reservation } }
                }
                combine(withTrips, reservationRepository.observePendingReservationIds(), clock.minuteTicks()) { pairs, pending, _ ->
                    val now = LocalDateTime.now(clock)
                    val entries = pairs.map { (trip, reservation) ->
                        MyTripsEntry(
                            trip,
                            reservation.status,
                            isPendingSync = reservation.id in pending,
                            hasStarted = trip.schedule.hasDepartedAt(now),
                        )
                    }
                    entries.split { it.reservationStatus?.isActive == true && it.trip.isUpcomingAt(now) }
                }
            }
        }.distinctUntilChanged()
}
