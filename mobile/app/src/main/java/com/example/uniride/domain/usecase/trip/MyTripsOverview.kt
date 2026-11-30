package com.example.uniride.domain.usecase.trip

import com.example.uniride.domain.model.PassengerTripStage
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.Trip

/** One trip of Mis viajes (B10, C9). */
data class MyTripsEntry(
    val trip: Trip,
    /** The status of the passenger's reservation; `null` for a trip the user drives. */
    val reservationStatus: ReservationStatus?,
    /** Created or changed on this phone and not sent yet (isSync = false). */
    val isPendingSync: Boolean,
    /** The trip already left. */
    val hasStarted: Boolean = false,
    /** Requests of other students waiting for the answer of the driver; `0` on a trip the user does not drive. */
    val pendingRequests: Int = 0,
) {
    /** Where the trip stands for the passenger, as Inicio and Mi viaje say it; `null` for the driver. */
    val stage: PassengerTripStage?
        get() = reservationStatus?.let { PassengerTripStage.of(trip.status, it, hasStarted) }
}

/**
 * Mis viajes split in its two tabs: [upcoming] (soonest first) and [history] (latest first).
 */
data class MyTripsOverview(
    val upcoming: List<MyTripsEntry> = emptyList(),
    val history: List<MyTripsEntry> = emptyList(),
) {
    val isEmpty: Boolean get() = upcoming.isEmpty() && history.isEmpty()
}

/** Splits the entries in Próximos (soonest first) and Historial (latest first). */
internal fun List<MyTripsEntry>.split(isUpcoming: (MyTripsEntry) -> Boolean): MyTripsOverview {
    val byDeparture = compareBy<MyTripsEntry>({ it.trip.schedule.departureDate }, { it.trip.schedule.departureTime })
    val (upcoming, history) = partition(isUpcoming)
    return MyTripsOverview(
        upcoming = upcoming.sortedWith(byDeparture),
        history = history.sortedWith(byDeparture.reversed()),
    )
}
