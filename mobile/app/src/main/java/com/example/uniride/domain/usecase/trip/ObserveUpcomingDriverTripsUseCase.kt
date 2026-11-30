package com.example.uniride.domain.usecase.trip

import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.repository.TripRepository
import com.example.uniride.domain.usecase.minuteTicks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Trips the user drives that are still current (RF02, C1/C4): the ones [Trip.isUpcomingAt], that is
 * `ABIERTO` or `COMPLETO` and not left, or left less than [Trip.UPCOMING_GRACE] ago and not
 * finished yet, so the driver can still finish them. The ones that did not leave come first,
 * soonest first, so the panel of the Inicio is always the next trip; a trip that already left
 * follows them in the list. Read from the phone, so it works offline and includes the ones not
 * synced yet, and it moves on with the clock when a trip leaves or its window ends.
 */
class ObserveUpcomingDriverTripsUseCase @Inject constructor(
    private val tripRepository: TripRepository,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<List<Trip>> =
        combine(tripRepository.observeMyPublishedTrips(), clock.minuteTicks()) { trips, _ ->
            val now = LocalDateTime.now(clock)
            trips
                .filter { it.isUpcomingAt(now) }
                .sortedWith(
                    compareBy<Trip>({ it.schedule.hasDepartedAt(now) }, { it.schedule.departureDate }, { it.schedule.departureTime }),
                )
        }.distinctUntilChanged()
}
