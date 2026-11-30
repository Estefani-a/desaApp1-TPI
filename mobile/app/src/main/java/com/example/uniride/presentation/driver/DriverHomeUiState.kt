package com.example.uniride.presentation.driver

import androidx.annotation.StringRes
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.RejectedTrip
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.Greeting
import com.example.uniride.presentation.common.UnknownToday
import java.time.LocalDate

/**
 * State of the Inicio of the driver (RF02, RF04): C1 without a published trip; with one, C4/C6 (the
 * panel of the next trip, which has its own state) and the other upcoming trips under it.
 */
data class DriverHomeUiState(
    val content: ContentState<DriverHomeContent> = ContentState.Loading,
    val isOffline: Boolean = false,
    val greeting: Greeting = Greeting.MORNING,
    val firstName: String? = null,
    /** Vehicle of the profile, for the card of C1; `null` leads the button to load it (D2). */
    val vehicle: Vehicle? = null,
) {
    /** Next trip of the driver: the one the panel shows. `null` without upcoming trips (C1). */
    val nextTrip: Trip? get() = (content as? ContentState.Success)?.data?.trips?.firstOrNull()
}

/** What C1 lists: the notices of rejected trips on top and the upcoming trips under them. */
data class DriverHomeContent(
    val rejections: List<RejectedTrip> = emptyList(),
    val trips: List<Trip> = emptyList(),
    /** Trips created on this phone that the server did not confirm yet. */
    val pendingTripIds: Set<TripId> = emptySet(),
    val campusNames: Map<CampusCode, String> = emptyMap(),
    /** Requests waiting for an answer by trip; a trip without any is not in the map. */
    val requestCounts: Map<TripId, Int> = emptyMap(),
    /** Today in Buenos Aires, from the clock of the ViewModel, to say "Hoy" or the date. */
    val today: LocalDate = UnknownToday,
) {
    /** Requests waiting for the answer of the driver on [tripId]. */
    fun pendingRequestsOf(tripId: TripId): Int = requestCounts[tripId] ?: 0
}

sealed interface DriverHomeAction {
    data object Refresh : DriverHomeAction
    data object PublishTrip : DriverHomeAction
    data object EditVehicle : DriverHomeAction
    data class OpenTrip(val tripId: String) : DriverHomeAction
    data class DismissRejection(val tripId: String) : DriverHomeAction
}

sealed interface DriverHomeEffect {
    data object NavigateToPublish : DriverHomeEffect
    data object NavigateToVehicle : DriverHomeEffect
    data class NavigateToPanel(val tripId: String) : DriverHomeEffect
    data class ShowMessage(@param:StringRes val messageRes: Int) : DriverHomeEffect
}
