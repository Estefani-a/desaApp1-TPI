package com.example.uniride.presentation.detail

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.uniride.R
import com.example.uniride.presentation.navigation.navigateToHome
import com.example.uniride.presentation.reservations.DriverPanelRoute
import kotlinx.serialization.Serializable

/**
 * B3 Detalle del viaje, with "Solicitar asiento" (RF04). Reads the trip from Room. Once the
 * request is saved the user goes back to the Home, where the card of the request is (B4).
 */
@Serializable
data class TripDetailRoute(val tripId: String)

fun NavGraphBuilder.detailGraph(navController: NavController) {
    composable<TripDetailRoute> {
        TripDetailRoute(
            titleRes = R.string.detail_title,
            onBack = { navController.popBackStack() },
            onGoHome = { navController.navigateToHome() },
            onOpenDriverPanel = { tripId -> navController.navigate(DriverPanelRoute(tripId)) },
        )
    }
}
