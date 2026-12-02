package com.example.uniride.domain.usecase.reservation

import com.example.uniride.domain.model.Reservation
import com.example.uniride.domain.model.ReservationId
import com.example.uniride.domain.model.ReservationRejection
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.repository.ReservationRepository
import com.example.uniride.domain.repository.TripRepository
import com.example.uniride.domain.usecase.minuteTicks
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** A request as the driver panel (C4) shows it. */
data class DriverRequest(
    val reservation: Reservation,
    /** The answer was given on the phone and not sent yet. */
    val isPendingSync: Boolean,
    /** Why the server did not accept the answer, if it did not (for example, no seats left). */
    val rejection: ReservationRejection?,
) {
    val canBeAnswered: Boolean get() = reservation.canBeAnswered
}

/** The driver panel (C4) of one trip. */
data class DriverPanel(
    val trip: Trip,
    /** Pending first, then accepted, then the rest; oldest first inside each group. */
    val requests: List<DriverRequest>,
    val hasStarted: Boolean,
    /** The trip was published on this phone and the server did not confirm it yet (C4a). */
    val isTripPendingSync: Boolean = false,
) {
    /** Requests still waiting for an answer, or with the notice of an answer the server refused. */
    val pendingRequests: List<DriverRequest>
        get() = requests.filter { it.reservation.canBeAnswered || (it.rejection != null && !it.reservation.isActive) }

    /**
     * The driver can finish the trip (C6, C7): it is open or full, the server already has it, and
     * it is full or it already left (otherwise there is still time to get passengers).
     */
    val canBeFinished: Boolean
        get() = (trip.status == TripStatus.ABIERTO || trip.status == TripStatus.COMPLETO) &&
            !isTripPendingSync && (trip.availableSeats == 0 || hasStarted)

    /**
     * The driver can cancel the trip (C4, menu ⋮): it is open or full, it did not leave yet and the
     * server already has it (the server cancels it and its active reservations).
     */
    val canBeCancelled: Boolean
        get() = (trip.status == TripStatus.ABIERTO || trip.status == TripStatus.COMPLETO) &&
            !isTripPendingSync && !hasStarted

    /** Passengers that travel on the trip (accepted). Only these show their phone (RNF07). */
    val confirmed: List<DriverRequest>
        get() = requests.filter { it.reservation.status == ReservationStatus.ACEPTADA }
}

/**
 * The requests of a trip the user drives (RF04, C4), from the phone. `null` if the trip is not
 * on the phone. The requests come in with `ReservationRepository.refreshTripReservations`.
 *
 * Whether the trip already left depends on the clock, not only on Room, so the panel is built
 * again every minute: "Finalizar viaje" appears when the departure time comes even if nothing else
 * changed.
 */
class ObserveDriverPanelUseCase @Inject constructor(
    private val tripRepository: TripRepository,
    private val reservationRepository: ReservationRepository,
    private val clock: Clock,
) {
    operator fun invoke(tripId: TripId): Flow<DriverPanel?> {
        val saved = combine(
            tripRepository.observeTrip(tripId),
            reservationRepository.observeTripReservations(tripId),
            reservationRepository.observePendingReservationIds(),
            reservationRepository.observeRejections(),
            tripRepository.observePendingTripIds(),
        ) { trip, reservations, pending, rejections, pendingTrips ->
            SavedPanel(trip, reservations, pending, rejections, pendingTrips)
        }
        return combine(saved, clock.minuteTicks()) { data, _ ->
            val trip = data.trip ?: return@combine null
            DriverPanel(
                trip = trip,
                requests = data.reservations
                    .sortedWith(compareBy({ ORDER.indexOf(it.status) }, { it.reservedAt }))
                    .map { DriverRequest(it, it.id in data.pending, data.rejections[it.id]) },
                hasStarted = trip.schedule.hasDepartedAt(LocalDateTime.now(clock)),
                isTripPendingSync = trip.id in data.pendingTrips,
            )
        }.distinctUntilChanged()
    }

    private class SavedPanel(
        val trip: Trip?,
        val reservations: List<Reservation>,
        val pending: Set<ReservationId>,
        val rejections: Map<ReservationId, ReservationRejection>,
        val pendingTrips: Set<TripId>,
    )

    private companion object {
        val ORDER = listOf(
            ReservationStatus.PENDIENTE,
            ReservationStatus.ACEPTADA,
            ReservationStatus.RECHAZADA,
            ReservationStatus.CANCELADA,
        )
    }
}
