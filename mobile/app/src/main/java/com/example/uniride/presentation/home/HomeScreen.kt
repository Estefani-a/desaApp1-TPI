package com.example.uniride.presentation.home

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.uniride.domain.model.AppMode
import com.example.uniride.presentation.driver.DriverHomeRoute
import com.example.uniride.presentation.passenger.PassengerHomeRoute

/**
 * What the dynamic start shows in passenger mode: B1, the feed (RF03) with the active trip on top
 * when there is one (RF04, B4/B5/B7), with the callbacks to open the active trip (B6) and a trip
 * of the feed (B3).
 *
 * Like [DriverHome], it exists so instrumented tests, which have no Hilt, can swap the screen
 * (its ViewModel comes from Hilt) for a plain composable; the app always uses [DefaultPassengerHome].
 */
typealias PassengerHome = @Composable (onOpenMyTrip: (tripId: String) -> Unit, onOpenTrip: (tripId: String) -> Unit) -> Unit

val DefaultPassengerHome: PassengerHome = { onOpenMyTrip, onOpenTrip ->
    PassengerHomeRoute(onOpenMyTrip = onOpenMyTrip, onOpenTrip = onOpenTrip)
}

/**
 * What the dynamic start shows in driver mode: C1 or C4/C6 (RF02, RF04) with the callbacks to
 * publish a trip, to open one and to edit the vehicle (D2). It exists so instrumented tests, which have no Hilt, can swap
 * C1 (its ViewModel comes from Hilt) for a plain composable; the app always uses [DefaultDriverHome].
 */
typealias DriverHome = @Composable (
    onPublishTrip: () -> Unit,
    onOpenTrip: (tripId: String) -> Unit,
    onEditVehicle: () -> Unit,
) -> Unit

val DefaultDriverHome: DriverHome = { onPublishTrip, onOpenTrip, onEditVehicle ->
    DriverHomeRoute(onPublishTrip = onPublishTrip, onOpenTrip = onOpenTrip, onEditVehicle = onEditVehicle)
}

/** Dynamic start: B1 Inicio del pasajero (RF03, RF04) or C1 Inicio del conductor (RF02), by mode. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
    passengerHome: PassengerHome = DefaultPassengerHome,
    driverHome: DriverHome = DefaultDriverHome,
) {
    Box(modifier) {
        when (state.appMode) {
            AppMode.PASAJERO -> passengerHome(
                { tripId -> onAction(HomeAction.OpenMyTrip(tripId)) },
                { tripId -> onAction(HomeAction.OpenTrip(tripId)) },
            )

            AppMode.CONDUCTOR -> driverHome(
                { onAction(HomeAction.PublishTrip) },
                { tripId -> onAction(HomeAction.OpenDriverPanel(tripId)) },
                { onAction(HomeAction.EditVehicle) },
            )
        }
    }
}
