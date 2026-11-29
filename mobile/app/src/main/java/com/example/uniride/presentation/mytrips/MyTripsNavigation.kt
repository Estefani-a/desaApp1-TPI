package com.example.uniride.presentation.mytrips

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.uniride.domain.model.AppMode
import com.example.uniride.presentation.publish.PublishTripRoute
import com.example.uniride.presentation.reservations.DriverPanelRoute
import com.example.uniride.presentation.reservations.MyTripRoute
import kotlinx.serialization.Serializable

/** B10 / C9 Mis viajes: the trips of the user in the mode in use. */
@Serializable
data object MyTripsRoute

/**
 * Mis viajes slot. Exists so instrumented tests, which have no Hilt, can replace the screen (its
 * ViewModel comes from Hilt) with a plain composable; the app always uses [DefaultMyTripsContent].
 */
typealias MyTripsContent = @Composable (
    appMode: AppMode,
    onOpenMyTrip: (tripId: String) -> Unit,
    onOpenDriverPanel: (tripId: String) -> Unit,
    onPublishTrip: () -> Unit,
) -> Unit

val DefaultMyTripsContent: MyTripsContent = { appMode, onOpenMyTrip, onOpenDriverPanel, onPublishTrip ->
    MyTripsRoute(
        appMode = appMode,
        onOpenMyTrip = onOpenMyTrip,
        onOpenDriverPanel = onOpenDriverPanel,
        onPublishTrip = onPublishTrip,
    )
}

fun NavGraphBuilder.myTripsGraph(
    navController: NavController,
    appMode: () -> AppMode,
    myTripsContent: MyTripsContent = DefaultMyTripsContent,
) {
    composable<MyTripsRoute> {
        myTripsContent(
            appMode(),
            { tripId -> navController.navigate(MyTripRoute(tripId)) },
            { tripId -> navController.navigate(DriverPanelRoute(tripId)) },
            { navController.navigate(PublishTripRoute) },
        )
    }
}
