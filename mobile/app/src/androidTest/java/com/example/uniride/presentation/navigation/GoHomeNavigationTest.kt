package com.example.uniride.presentation.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.testing.TestNavHostController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.uniride.presentation.detail.SeatRequestedRoute
import com.example.uniride.presentation.detail.TripDetailRoute
import com.example.uniride.presentation.home.HomeRoute
import com.example.uniride.presentation.mytrips.MyTripsRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.reflect.KClass

/**
 * "Volver al inicio" of B5 Solicitud enviada. The graph has the real routes with empty screens:
 * the real ones have Hilt ViewModels and this test has no Hilt.
 */
@RunWith(AndroidJUnit4::class)
class GoHomeNavigationTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: TestNavHostController

    private fun start() {
        rule.setContent {
            val context = LocalContext.current
            navController = remember {
                TestNavHostController(context).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
            }
            NavHost(navController, startDestination = MainGraphRoute) {
                navigation<MainGraphRoute>(startDestination = HomeRoute) {
                    composable<HomeRoute> {}
                    composable<MyTripsRoute> {}
                    composable<TripDetailRoute> {}
                    composable<SeatRequestedRoute> {}
                }
            }
        }
    }

    private fun backStack(): List<KClass<*>> =
        navController.currentBackStack.value.mapNotNull { entry ->
            listOf(HomeRoute::class, MyTripsRoute::class, TripDetailRoute::class, SeatRequestedRoute::class)
                .firstOrNull { entry.destination.hasRoute(it) }
        }

    @Test
    fun volverAlInicioDesdeSolicitudEnviadaDejaSoloElInicio() {
        start()
        rule.runOnIdle {
            navController.navigate(TripDetailRoute(TRIP_ID))
            navController.navigate(SeatRequestedRoute(TRIP_ID)) { popUpTo<TripDetailRoute> { inclusive = true } }
        }

        rule.runOnIdle { navController.navigateToHome() }
        rule.waitForIdle()

        assertEquals(listOf(HomeRoute::class), backStack())
    }

    @Test
    fun volverAlInicioDespuesDeCambiarDePestanaTambienFunciona() {
        start()
        rule.runOnIdle { navController.navigateToTab(TopLevelDestination.MY_TRIPS) }
        rule.runOnIdle { navController.navigateToTab(TopLevelDestination.HOME) }
        rule.runOnIdle {
            navController.navigate(TripDetailRoute(TRIP_ID))
            navController.navigate(SeatRequestedRoute(TRIP_ID)) { popUpTo<TripDetailRoute> { inclusive = true } }
        }

        rule.runOnIdle { navController.navigateToHome() }
        rule.waitForIdle()

        assertEquals(listOf(HomeRoute::class), backStack())
    }

    private companion object {
        const val TRIP_ID = "3f1c2a9e-1111-4b2c-9d3e-123456789abc"
    }
}
