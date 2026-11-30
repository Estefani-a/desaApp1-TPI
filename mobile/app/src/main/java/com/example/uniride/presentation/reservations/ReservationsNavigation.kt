package com.example.uniride.presentation.reservations

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.uniride.presentation.detail.TripDetailRoute
import kotlinx.serialization.Serializable

/** C4 Panel del conductor: requests of a trip (RF04). Opened by the push of a new request. */
@Serializable
data class DriverPanelRoute(val tripId: String)

fun NavGraphBuilder.reservationsGraph(navController: NavController) {
    composable<DriverPanelRoute> { entry ->
        DriverPanelRoute(
            tripId = entry.toRoute<DriverPanelRoute>().tripId,
            onBack = { navController.popBackStack() },
            onOpenTrip = { tripId -> navController.navigate(TripDetailRoute(tripId)) },
        )
    }
}
