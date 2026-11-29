package com.example.uniride.presentation.feed

import androidx.annotation.StringRes
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.Direction
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.TripFilters
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.Greeting
import com.example.uniride.presentation.common.UnknownToday
import java.time.LocalDate
import java.time.LocalTime

/** State of B1 Inicio del pasajero / Explorar (RF03). */
data class FeedUiState(
    val content: ContentState<List<Trip>> = ContentState.Loading,
    /** The filters in force. The direction is always chosen (saved one, or the default of the hour). */
    val filters: TripFilters = TripFilters(direction = Direction.VUELTA),
    val campuses: List<Campus> = emptyList(),
    /** Days the date filter offers: today and the next ones. */
    val dateOptions: List<LocalDate> = emptyList(),
    /** Today in Buenos Aires, from the clock of the ViewModel, to say "Hoy" or the date. */
    val today: LocalDate = UnknownToday,
    val isOffline: Boolean = false,
    val isRefreshing: Boolean = false,
    /** Time of the last successful refresh, for "Actualizado HH:MM". */
    val lastUpdatedAt: LocalTime? = null,
    val greeting: Greeting = Greeting.NIGHT,
    /** First name of the student for "Buenas noches, Nicolás"; `null` until the profile is known. */
    val firstName: String? = null,
) {
    val campusNames: Map<CampusCode, String> get() = campuses.associate { it.code to it.name }

    /** Any filter besides the direction, which is always on and "Restablecer filtros" keeps. */
    val hasExtraFilters: Boolean
        get() = filters.campus != null || filters.date != null || filters.shift != null
}

sealed interface FeedAction {
    data class ChangeFilters(val filters: TripFilters) : FeedAction

    /** Back to the default filters, keeping the direction chosen. */
    data object ClearFilters : FeedAction
    data object Refresh : FeedAction
    data class OpenTrip(val tripId: String) : FeedAction
}

sealed interface FeedEffect {
    data class NavigateToDetail(val tripId: String) : FeedEffect
    data class ShowMessage(@param:StringRes val messageRes: Int) : FeedEffect
}
