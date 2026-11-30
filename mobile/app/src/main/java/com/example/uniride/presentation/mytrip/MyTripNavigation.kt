package com.example.uniride.presentation.mytrip

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.uniride.presentation.navigation.navigateToHome
import kotlinx.serialization.Serializable

/** B6 Mi viaje: trip of the passenger, readable offline (RF04). Opened by the push of an answer. */
@Serializable
data class MyTripRoute(val tripId: String)

/** Registers B6 Mi viaje. After cancelling (B8) the user goes back to Inicio, where the snackbar says it. */
fun NavGraphBuilder.myTripGraph(navController: NavController) {
    composable<MyTripRoute> {
        MyTripRoute(
            onBack = { navController.popBackStack() },
            onGoHome = { navController.navigateToHome() },
        )
    }
}
