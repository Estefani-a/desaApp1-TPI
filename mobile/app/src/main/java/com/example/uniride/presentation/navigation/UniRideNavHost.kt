package com.example.uniride.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.navigation
import com.example.uniride.domain.model.AppMode
import com.example.uniride.presentation.auth.AuthGraphRoute
import com.example.uniride.presentation.auth.DefaultLoginContent
import com.example.uniride.presentation.auth.LoginContent
import com.example.uniride.presentation.auth.authGraph
import com.example.uniride.presentation.detail.detailGraph
import com.example.uniride.presentation.home.DefaultDriverHome
import com.example.uniride.presentation.home.DefaultPassengerHome
import com.example.uniride.presentation.home.DriverHome
import com.example.uniride.presentation.home.HomeRoute
import com.example.uniride.presentation.home.PassengerHome
import com.example.uniride.presentation.home.homeGraph
import com.example.uniride.presentation.mytrip.myTripGraph
import com.example.uniride.presentation.mytrips.DefaultMyTripsContent
import com.example.uniride.presentation.mytrips.MyTripsContent
import com.example.uniride.presentation.mytrips.myTripsGraph
import com.example.uniride.presentation.profile.DefaultProfileContent
import com.example.uniride.presentation.profile.ProfileContent
import com.example.uniride.presentation.profile.profileGraph
import com.example.uniride.presentation.publish.publishGraph
import com.example.uniride.presentation.reservations.reservationsGraph
import kotlinx.serialization.Serializable

/** Subgraph of everything that needs a session. */
@Serializable
data object MainGraphRoute

/**
 * Root of the navigation (CONVENCIONES §7.6). It only calls the subgraph of each area: every
 * area adds its screens in its own `xxxGraph` file, not here.
 *
 * @param startDestination [AuthGraphRoute] without session, [MainGraphRoute] with one
 * @param passengerHome, [driverHome], [myTripsContent], [loginContent] and [profileContent] only exist so
 * instrumented tests without Hilt can replace Hilt-backed screens
 */
@Composable
fun UniRideNavHost(
    navController: NavHostController,
    appMode: AppMode,
    modifier: Modifier = Modifier,
    startDestination: Any = AuthGraphRoute,
    passengerHome: PassengerHome = DefaultPassengerHome,
    driverHome: DriverHome = DefaultDriverHome,
    myTripsContent: MyTripsContent = DefaultMyTripsContent,
    loginContent: LoginContent = DefaultLoginContent,
    profileContent: ProfileContent = DefaultProfileContent,
) {
    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        authGraph(navController, loginContent = loginContent)
        navigation<MainGraphRoute>(startDestination = HomeRoute) {
            homeGraph(navController, appMode = { appMode }, passengerHome = passengerHome, driverHome = driverHome)
            myTripsGraph(navController, appMode = { appMode }, myTripsContent = myTripsContent)
            detailGraph(navController)
            publishGraph(navController)
            myTripGraph(navController)
            reservationsGraph(navController)
            profileGraph(navController, profileContent = profileContent)
        }
    }
}
