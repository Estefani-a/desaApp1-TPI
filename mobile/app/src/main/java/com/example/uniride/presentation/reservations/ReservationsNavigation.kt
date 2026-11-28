package com.example.uniride.presentation.reservations

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.uniride.presentation.detail.TripDetailRoute
import com.example.uniride.presentation.mytrip.MyTripRoute as MyTripScreenRoute
import com.example.uniride.presentation.navigation.navigateToHome
import kotlinx.serialization.Serializable

/** B6 Mi viaje: trip of the passenger, readable offline (RF04). Opened by the push of an answer. */
@Serializable
data class MyTripRoute(val tripId: String)

/** C4 Panel del conductor: requests of a trip (RF04). Opened by the push of a new request. */
@Serializable
data class DriverPanelRoute(val tripId: String)

fun NavGraphBuilder.reservationsGraph(navController: NavController) {
    composable<MyTripRoute> {
        // After cancelling (B8) the user goes back to Inicio, where the snackbar says it
        MyTripScreenRoute(
            onBack = { navController.popBackStack() },
            onGoHome = { navController.navigateToHome() },
        )
    }
    composable<DriverPanelRoute> { entry ->
        DriverPanelRoute(
            tripId = entry.toRoute<DriverPanelRoute>().tripId,
            onBack = { navController.popBackStack() },
            onOpenTrip = { tripId -> navController.navigate(TripDetailRoute(tripId)) },
        )
    }
}
