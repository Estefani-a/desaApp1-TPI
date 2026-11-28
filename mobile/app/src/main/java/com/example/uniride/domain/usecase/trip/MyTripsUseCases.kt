package com.example.uniride.domain.usecase.trip

import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.repository.ReservationRepository
import com.example.uniride.domain.repository.TripRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

/** One trip of Mis viajes (B10, C9). */
data class MyTripsEntry(
    val trip: Trip,
    /** The status of the passenger's reservation; `null` for a trip the user drives. */
    val reservationStatus: ReservationStatus?,
    /** Created or changed on this phone and not sent yet (isSync = false). */
    val isPendingSync: Boolean,
)

/**
 * Mis viajes split in its two tabs: [upcoming] (soonest first) and [history] (latest first).
 */
data class MyTripsOverview(
    val upcoming: List<MyTripsEntry> = emptyList(),
    val history: List<MyTripsEntry> = emptyList(),
) {
    val isEmpty: Boolean get() = upcoming.isEmpty() && history.isEmpty()
}

/**
 * B10 Mis viajes of the passenger: the trips where they asked for a seat, from the phone (works
 * offline). A trip is upcoming while the reservation is pending or accepted and the trip is
 * still open or full and has not left; everything else is history. With several reservations on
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
            // Newest first: distinctBy keeps the latest reservation of each trip
            val latest = reservations.distinctBy { it.tripId }
            if (latest.isEmpty()) {
                flowOf(MyTripsOverview())
            } else {
                val withTrips = combine(latest.map { tripRepository.observeTrip(it.tripId) }) { trips ->
                    latest.zip(trips.toList()).mapNotNull { (reservation, trip) -> trip?.let { it to reservation } }
                }
                combine(withTrips, reservationRepository.observePendingReservationIds()) { pairs, pending ->
                    val now = LocalDateTime.now(clock)
                    val entries = pairs.map { (trip, reservation) ->
                        MyTripsEntry(trip, reservation.status, isPendingSync = reservation.id in pending)
                    }
                    entries.split { it.reservationStatus?.isActive == true && it.trip.isAhead(now) }
                }
            }
        }.distinctUntilChanged()
}

/**
 * C9 Mis viajes of the driver: every trip they published, from the phone (works offline). A trip
 * is upcoming while it is open or full and has not left; everything else is history.
 */
class ObserveDriverTripsUseCase @Inject constructor(
    private val tripRepository: TripRepository,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<MyTripsOverview> =
        combine(tripRepository.observeMyPublishedTrips(), tripRepository.observePendingTripIds()) { trips, pending ->
            val now = LocalDateTime.now(clock)
            trips
                .map { MyTripsEntry(it, reservationStatus = null, isPendingSync = it.id in pending) }
                .split { it.trip.isAhead(now) }
        }.distinctUntilChanged()
}

private val UPCOMING_STATUSES = setOf(TripStatus.ABIERTO, TripStatus.COMPLETO)

private fun Trip.isAhead(now: LocalDateTime): Boolean = status in UPCOMING_STATUSES && !schedule.hasDepartedAt(now)

private fun List<MyTripsEntry>.split(isUpcoming: (MyTripsEntry) -> Boolean): MyTripsOverview {
    val byDeparture = compareBy<MyTripsEntry>({ it.trip.schedule.departureDate }, { it.trip.schedule.departureTime })
    val (upcoming, history) = partition(isUpcoming)
    return MyTripsOverview(
        upcoming = upcoming.sortedWith(byDeparture),
        history = history.sortedWith(byDeparture.reversed()),
    )
}
