package com.example.uniride.domain.usecase.reservation

import com.example.uniride.domain.model.PassengerTripStage
import com.example.uniride.domain.model.Reservation
import com.example.uniride.domain.model.ReservationRejection
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripStatus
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

/** The trip the passenger is going on (B6 "Mi viaje" and the card of the start). */
data class MyTrip(
    /** The trip as the passenger may see it: the plate and the phone only if the seat is confirmed (RNF07). */
    val trip: Trip,
    val reservation: Reservation,
    /** The reservation changed on the phone and was not sent yet. */
    val isPendingSync: Boolean,
    /** Why the server did not accept the last change, if it did not (for example, a late cancel). */
    val rejection: ReservationRejection?,
    /** The trip already left. */
    val hasStarted: Boolean = false,
) {
    /** Same classification as Mi viaje (B6): the Inicio and Mi viaje never disagree about a trip. */
    val stage: PassengerTripStage get() = PassengerTripStage.of(trip.status, reservation.status, hasStarted)
}

/**
 * The passenger's next trip (RF04, B6): among the trips where they hold a pending or accepted
 * reservation and that are not finished or cancelled, the one that leaves first. If there is
 * none, a trip the driver cancelled or whose request the driver rejected (B7) that has not left
 * yet, so the passenger sees why there is no seat, unless they already closed that card with "Buscar
 * otros viajes": then the next one is shown. It reads only the phone, so a confirmed trip is readable offline (preentrega 12.1).
 * `null` if there is none.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveMyActiveTripUseCase @Inject constructor(
    private val tripRepository: TripRepository,
    private val reservationRepository: ReservationRepository,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<MyTrip?> =
        combine(
            reservationRepository.observeMyReservations(),
            reservationRepository.observeDismissedEnded(),
        ) { reservations, dismissed ->
            // The ones whose card the passenger already closed do not come back, so the next one can show
            reservations.filter { it.id !in dismissed }
        }.flatMapLatest { reservations ->
            // A cancelled trip cancels its reservations too, so the cancelled ones can show it
            val candidates = reservations.filter { it.isActive || it.status in ENDED }
            if (candidates.isEmpty()) {
                flowOf(null)
            } else {
                val withTrips = combine(candidates.map { reservation -> tripRepository.observeTrip(reservation.tripId) }) { trips ->
                    candidates.zip(trips.toList()).mapNotNull { (reservation, trip) -> trip?.let { it to reservation } }
                }
                combine(
                    withTrips,
                    reservationRepository.observePendingReservationIds(),
                    reservationRepository.observeRejections(),
                    clock.minuteTicks(),
                ) { pairs, pending, rejections, _ ->
                    pickNext(pairs)?.let { (trip, reservation) ->
                        MyTrip(
                            trip = trip.visibleTo(reservation.status),
                            reservation = reservation,
                            isPendingSync = reservation.id in pending,
                            rejection = rejections[reservation.id],
                            hasStarted = trip.schedule.hasDepartedAt(LocalDateTime.now(clock)),
                        )
                    }
                }
            }
        }.distinctUntilChanged()

    private fun pickNext(pairs: List<Pair<Trip, Reservation>>): Pair<Trip, Reservation>? {
        val byDeparture = compareBy<Pair<Trip, Reservation>>({ it.first.schedule.departureDate }, { it.first.schedule.departureTime })
        val now = LocalDateTime.now(clock)
        val upcoming = pairs.filter { (trip, reservation) -> reservation.isActive && trip.isUpcomingAt(now) }
        if (upcoming.isNotEmpty()) return upcoming.minWith(byDeparture)
        return pairs
            .filter { (trip, reservation) ->
                val explained = trip.status == TripStatus.CANCELADO || reservation.status == ReservationStatus.RECHAZADA
                explained && trip.status != TripStatus.FINALIZADO && !trip.schedule.hasDepartedAt(now)
            }
            .minWithOrNull(byDeparture)
    }

    private companion object {
        val ENDED = setOf(ReservationStatus.CANCELADA, ReservationStatus.RECHAZADA)
    }
}
