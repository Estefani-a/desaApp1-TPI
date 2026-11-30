package com.example.uniride.presentation.navigation

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.core.util.Consumer
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.uniride.domain.model.AppMode
import com.example.uniride.presentation.auth.AuthGraphRoute
import com.example.uniride.presentation.auth.DefaultLoginContent
import com.example.uniride.presentation.auth.LoginContent
import com.example.uniride.presentation.auth.LoginRoute
import com.example.uniride.presentation.auth.splash.SplashScreen
import com.example.uniride.presentation.common.AppSnackbar
import com.example.uniride.presentation.common.LocalAppSnackbar
import com.example.uniride.presentation.home.DefaultDriverHome
import com.example.uniride.presentation.home.DefaultPassengerHome
import com.example.uniride.presentation.home.DriverHome
import com.example.uniride.presentation.home.HomeRoute
import com.example.uniride.presentation.home.PassengerHome
import com.example.uniride.presentation.mytrips.DefaultMyTripsContent
import com.example.uniride.presentation.mytrips.MyTripsContent
import com.example.uniride.presentation.profile.DefaultProfileContent
import com.example.uniride.presentation.profile.ProfileContent
import com.example.uniride.presentation.push.NotificationPermissionPrompt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Entry of the app: reads the session and the mode from [AppViewModel] and draws [UniRideApp].
 * While the session is being read it shows A1 Splash, so the app does not flash the login to
 * someone who is logged in.
 */
@Composable
fun UniRideAppRoute(
    modifier: Modifier = Modifier,
    viewModel: AppViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    LaunchedEffect(viewModel, navController) {
        viewModel.effects.collect { effect ->
            when (effect) {
                AppEffect.SessionEnded -> navController.navigateToAuth()
            }
        }
    }

    if (state.session == SessionStatus.LOADING) {
        SplashScreen(modifier)
        return
    }
    // The start is decided once: logging in or out later navigates, it does not rebuild the graph
    val startsLoggedIn = rememberSaveable { state.session == SessionStatus.LOGGED_IN }

    UniRideApp(
        appMode = state.appMode,
        availableModes = state.availableModes,
        userName = state.userName,
        onModeChange = { viewModel.onAction(AppAction.ChangeMode(it)) },
        modifier = modifier,
        startDestination = if (startsLoggedIn) MainGraphRoute else AuthGraphRoute,
        navController = navController,
        messages = viewModel.messages,
    )

    // Contextual POST_NOTIFICATIONS prompt (RNF08), driven by domain events after seat request or trip publish
    NotificationPermissionPrompt()

    // Here, after the NavHost: a push read while the session loaded waits until the graph exists
    LaunchedEffect(state.pendingPush) {
        state.pendingPush?.let { destination ->
            navController.openFromPush(destination)
            viewModel.onAction(AppAction.PushOpened)
        }
    }
}

/**
 * Shell of the app, as in the guide: the bottom bar (Inicio · Mis viajes · Perfil) around
 * [UniRideNavHost] and, on Inicio and Mis viajes, the bar with the mode selector and the bell.
 * Choosing a mode keeps the tab: the same tab shows the screens of the other mode.
 *
 * @param userName full name of the user, for the initials of the Perfil tab
 * @param messages what ViewModels post with `AppMessages` to be shown in the snackbar of the shell
 * @param passengerHome, [driverHome], [myTripsContent], [loginContent] and [profileContent] only exist so
 * instrumented tests, which have no Hilt, can replace Hilt-backed screens with plain composables;
 * the app uses the defaults.
 */
@Composable
fun UniRideApp(
    appMode: AppMode,
    availableModes: Set<AppMode>,
    onModeChange: (AppMode) -> Unit,
    modifier: Modifier = Modifier,
    userName: String? = null,
    startDestination: Any = AuthGraphRoute,
    navController: NavHostController = rememberNavController(),
    passengerHome: PassengerHome = DefaultPassengerHome,
    driverHome: DriverHome = DefaultDriverHome,
    myTripsContent: MyTripsContent = DefaultMyTripsContent,
    loginContent: LoginContent = DefaultLoginContent,
    profileContent: ProfileContent = DefaultProfileContent,
    messages: Flow<Int> = emptyFlow(),
) {
    val currentDestination = navController.currentBackStackEntryAsState().value?.destination
    val currentTab = currentDestination?.topLevelDestination()
    // A2 draws its ink header behind the status bar and handles the system insets itself
    val drawsBehindSystemBars = currentDestination?.hasRoute(LoginRoute::class) == true

    // MainActivity is singleTop (for pushes), so deep links arriving while the app is open
    // come through onNewIntent and need to be forwarded to NavController explicitly.
    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity, navController) {
        val listener = Consumer<Intent> { intent ->
            navController.handleDeepLink(intent)
        }
        activity?.addOnNewIntentListener(listener)
        onDispose { activity?.removeOnNewIntentListener(listener) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val appSnackbar = remember(snackbarHostState, scope) { AppSnackbar(snackbarHostState, scope) }
    val resources = LocalResources.current
    LaunchedEffect(messages) { messages.collect { appSnackbar.show(resources.getString(it)) } }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (currentTab?.showsModeBar == true) {
                UniRideModeBar(
                    appMode = appMode,
                    availableModes = availableModes,
                    onModeChange = { mode -> if (mode != appMode) onModeChange(mode) },
                )
            }
        },
        bottomBar = {
            if (currentTab != null) {
                UniRideBottomBar(
                    selected = currentTab,
                    userName = userName,
                    onTabClick = { tab -> navController.navigateToTab(tab) },
                )
            }
        },
    ) { innerPadding ->
        CompositionLocalProvider(LocalAppSnackbar provides appSnackbar) {
            UniRideNavHost(
                navController = navController,
                appMode = appMode,
                modifier = if (drawsBehindSystemBars) Modifier else Modifier.padding(innerPadding),
                startDestination = startDestination,
                passengerHome = passengerHome,
                driverHome = driverHome,
                myTripsContent = myTripsContent,
                loginContent = loginContent,
                profileContent = profileContent,
            )
        }
    }
}

/** Tab of the bottom bar that [this] destination belongs to, or `null` to hide the bar. */
private fun NavDestination.topLevelDestination(): TopLevelDestination? =
    TopLevelDestination.entries.firstOrNull { tab ->
        hierarchy.any { it.hasRoute(tab.routeClass) }
    }

/** Standard tab navigation: one copy of each tab, keeping the state of the others. */
internal fun NavController.navigateToTab(tab: TopLevelDestination) {
    navigate(tab.route) {
        popUpTo<HomeRoute> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Back to Inicio from a screen opened on top of it (for example "Volver al inicio" of B5).
 * [navigateToTab] does not work there: it would save the stack above Inicio and restore it right
 * away, so the user would stay where they were.
 */
internal fun NavController.navigateToHome() {
    if (!popBackStack<HomeRoute>(inclusive = false)) {
        navigate(HomeRoute) { launchSingleTop = true }
    }
}

/**
 * Opens the screen of a push on top of the Home tab, so going back leaves the user on the start
 * of the mode instead of wherever they were before the push. What was above Home is saved, like
 * when changing tabs: a half-filled form comes back when the user returns to its tab.
 */
internal fun NavController.openFromPush(destination: PushDestination) {
    navigate(destination.route) {
        popUpTo<HomeRoute> { saveState = true }
        launchSingleTop = true
    }
}

/**
 * Back to the start of the auth graph, forgetting the main area. Does nothing if the user is
 * already out of it (for example, the session expires while on the login screen).
 */
internal fun NavController.navigateToAuth() {
    val inMainArea = currentDestination?.hierarchy?.any { it.hasRoute(MainGraphRoute::class) } == true
    if (!inMainArea) return
    // The tabs were saved when switching (restoreState): the next user must not get them back.
    // Before navigating: the routes only resolve from inside the main graph.
    TopLevelDestination.entries.forEach { clearBackStack(it.route) }
    navigate(AuthGraphRoute) {
        popUpTo<MainGraphRoute> { inclusive = true }
    }
}
