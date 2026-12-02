package com.example.uniride.domain.usecase.trip

import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripFilters
import com.example.uniride.domain.repository.ProfileRepository
import com.example.uniride.domain.usecase.reservation.ObserveMyActiveTripUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * What the passenger finds in the feed of the Inicio (RF03, B1): the trips of [ObserveTripsUseCase]
 * without the ones the passenger does not have to choose again, which are the trips they drive
 * themselves and the trip they already hold (the active trip of B4, B5 or B7 is on its own card
 * above the list). Everything is read from the phone, so it works offline.
 */
class ObserveFeedTripsUseCase @Inject constructor(
    private val observeTrips: ObserveTripsUseCase,
    private val profileRepository: ProfileRepository,
    private val observeMyActiveTrip: ObserveMyActiveTripUseCase,
) {
    operator fun invoke(filters: TripFilters): Flow<List<Trip>> =
        combine(
            observeTrips(filters),
            profileRepository.observeCurrentUser().map { it?.id }.distinctUntilChanged(),
            observeMyActiveTrip().map { it?.trip?.id }.distinctUntilChanged(),
        ) { trips, userId, activeTripId ->
            trips.filter { trip -> trip.id != activeTripId && (userId == null || !trip.isDrivenBy(userId)) }
        }
}
