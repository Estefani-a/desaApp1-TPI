package com.example.uniride.presentation.mytrips

import androidx.annotation.StringRes
import com.example.uniride.domain.model.AppMode
import com.example.uniride.domain.model.CampusCode
import com.example.uniride.domain.usecase.trip.MyTripsEntry
import com.example.uniride.presentation.common.ContentState
import com.example.uniride.presentation.common.UnknownToday
import java.time.LocalDate

/** The two tabs of Mis viajes. */
enum class MyTripsTab { UPCOMING, HISTORY }

/**
 * State of Mis viajes (B10 for the passenger, C9 for the driver): the same tab of the bottom bar
 * shows the trips of the mode in use.
 *
 * @param content the trips of [selectedTab]
 */
data class MyTripsUiState(
    val mode: AppMode = AppMode.PASAJERO,
    val selectedTab: MyTripsTab = MyTripsTab.UPCOMING,
    val content: ContentState<List<MyTripsEntry>> = ContentState.Loading,
    val campusNames: Map<CampusCode, String> = emptyMap(),
    /** Today in Buenos Aires, from the clock of the ViewModel, to say "Hoy" or the date. */
    val today: LocalDate = UnknownToday,
    val isOffline: Boolean = false,
    /** Pull to refresh in progress, with trips on screen. */
    val isRefreshing: Boolean = false,
) {
    /** The driver can publish another trip from the end of Próximos. */
    val showsPublishAction: Boolean
        get() = mode == AppMode.CONDUCTOR && selectedTab == MyTripsTab.UPCOMING
}

sealed interface MyTripsAction {
    /** The mode of the shell changed (or the screen opened): it decides which trips to show. */
    data class ModeChanged(val mode: AppMode) : MyTripsAction
    data class SelectTab(val tab: MyTripsTab) : MyTripsAction
    data object Refresh : MyTripsAction

    /** "Publicar otro viaje" (C9, driver mode). */
    data object PublishTrip : MyTripsAction
    data class OpenTrip(val tripId: String) : MyTripsAction
}

sealed interface MyTripsEffect {
    /** B6 Mi viaje, for a trip the passenger booked. */
    data class NavigateToMyTrip(val tripId: String) : MyTripsEffect

    /** C4 Panel del conductor, for a trip the user drives. */
    data class NavigateToDriverPanel(val tripId: String) : MyTripsEffect

    /** Opens C2 Publicar viaje. */
    data object NavigateToPublish : MyTripsEffect
    data class ShowMessage(@param:StringRes val messageRes: Int) : MyTripsEffect
}
