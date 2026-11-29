package com.example.uniride.presentation.publish

import androidx.annotation.StringRes
import com.example.uniride.domain.model.Campus
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.model.Direction
import com.example.uniride.domain.model.Trip
import com.example.uniride.domain.model.Vehicle
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.UnknownToday
import java.time.LocalDate
import java.time.LocalTime

/** The fields of the form C2 that can show an error. */
enum class PublishField { CAMPUS, MEETING_POINT, NEIGHBORHOOD, DEPARTURE, ARRIVAL, SEATS, CONTRIBUTION }

/** The two steps of the flow, in one destination: C2 (the form) and C3 (review and publish). */
enum class PublishStep { FORM, REVIEW }

/** What C3 shows: the card as the passengers will see it and the driver's own vehicle. */
data class PublishPreview(
    val trip: Trip,
    val campusName: String?,
    /** `null` if the profile has no vehicle: publishing then fails with a message. */
    val vehicle: Vehicle?,
)

/** What the driver has typed or chosen so far. */
data class PublishTripForm(
    val campus: CampusCode? = null,
    val direction: Direction = Direction.VUELTA,
    val meetingPoint: String? = null,
    val neighborhood: String = "",
    val reference: String = "",
    val departureDate: LocalDate? = null,
    val departureTime: LocalTime? = null,
    val arrivalTime: LocalTime? = null,
    val seats: Int = DEFAULT_SEATS,
    /** Only digits, at most [MAX_CONTRIBUTION_DIGITS], so it always fits in an `Int`. */
    val contribution: String = "",
) {
    companion object {
        const val DEFAULT_SEATS = 3
        const val MAX_CONTRIBUTION_DIGITS = 6

        /** The estimated arrival is at most this long after the departure (it may cross midnight). */
        const val MAX_TRIP_HOURS = 4L
    }

    /** Whether the driver loaded anything, to confirm before closing the form (C2 note). */
    val hasData: Boolean
        get() = campus != null || neighborhood.isNotBlank() || reference.isNotBlank() ||
            departureTime != null || arrivalTime != null || contribution.isNotEmpty()
}

/** State of C2 Publicar viaje and C3 Revisar publicación (RF02). */
data class PublishTripUiState(
    /** The campuses of the selector; without them the form cannot be filled. */
    val campuses: ContentState<List<Campus>> = ContentState.Loading,
    val form: PublishTripForm = PublishTripForm(),
    /** Text of the error of each field that is wrong and the user already left or submitted. */
    val errors: Map<PublishField, Int> = emptyMap(),
    val isSubmitting: Boolean = false,
    val isOffline: Boolean = false,
    val step: PublishStep = PublishStep.FORM,
    /** Only in [PublishStep.REVIEW]. */
    val preview: PublishPreview? = null,
    /** Goes up each time "Revisar publicación" finds errors: the form scrolls to the first one. */
    val scrollToErrorRequest: Int = 0,
    /** Today in Buenos Aires, from the clock of the ViewModel: the first day the date picker allows. */
    val today: LocalDate = UnknownToday,
) {
    /** Meeting points of the chosen campus; empty until a campus is chosen. */
    val meetingPoints: List<String>
        get() = (campuses as? ContentState.Success)?.data
            ?.firstOrNull { it.code == form.campus }
            ?.meetingPoints
            .orEmpty()
}

sealed interface PublishTripAction {
    data class SelectCampus(val campus: CampusCode) : PublishTripAction
    data class SelectDirection(val direction: Direction) : PublishTripAction
    data class SelectMeetingPoint(val meetingPoint: String) : PublishTripAction
    data class ChangeNeighborhood(val value: String) : PublishTripAction
    data class ChangeReference(val value: String) : PublishTripAction
    data class ChangeDepartureDate(val date: LocalDate) : PublishTripAction
    data class ChangeDepartureTime(val time: LocalTime) : PublishTripAction

    /** `null` clears the optional arrival time. */
    data class ChangeArrivalTime(val time: LocalTime?) : PublishTripAction
    data class ChangeSeats(val seats: Int) : PublishTripAction
    data class ChangeContribution(val value: String) : PublishTripAction

    /** The user left [field]: from now on its error is shown. */
    data class FieldLeft(val field: PublishField) : PublishTripAction

    /** "Revisar publicación" (C2): checks the form and, if it is valid, goes to C3. */
    data object Review : PublishTripAction

    /** "Publicar viaje" (C3): saves the trip on the phone and schedules the sync. */
    data object Publish : PublishTripAction

    /** "Editar datos" or back (C3): returns to C2 with everything that was typed. */
    data object EditData : PublishTripAction
    data object RetryCampuses : PublishTripAction
}

sealed interface PublishTripEffect {
    /** Published: show [messageRes] and go back right away, without waiting for the Snackbar. */
    data class Published(@param:StringRes val messageRes: Int) : PublishTripEffect

    /** Message for the user; the form stays. */
    data class ShowMessage(@param:StringRes val messageRes: Int) : PublishTripEffect
}
