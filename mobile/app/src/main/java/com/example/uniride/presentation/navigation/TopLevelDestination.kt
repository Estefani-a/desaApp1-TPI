package com.example.uniride.presentation.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.uniride.R
import com.example.uniride.presentation.home.HomeRoute
import com.example.uniride.presentation.mytrips.MyTripsRoute
import com.example.uniride.presentation.profile.ProfileRoute
import kotlin.reflect.KClass

/**
 * Tabs of the bottom bar, as in the guide: Inicio · Mis viajes · Perfil, the same for the
 * passenger and the driver. What each tab shows depends on the mode. Perfil has no icon: it
 * shows the initials of the user ([iconRes] `null`).
 */
enum class TopLevelDestination(
    val route: Any,
    @param:DrawableRes val iconRes: Int?,
    @param:StringRes val labelRes: Int,
) {
    HOME(HomeRoute, R.drawable.ic_nav_home, R.string.nav_home),
    MY_TRIPS(MyTripsRoute, R.drawable.ic_nav_ticket, R.string.nav_my_trips),
    PROFILE(ProfileRoute, null, R.string.nav_profile),
    ;

    /** Used to know whether a destination of the back stack is this tab. */
    val routeClass: KClass<*> get() = route::class

    /** Tabs that show the mode selector and the bell on top (B1, B10, C1, C4, C9). */
    val showsModeBar: Boolean get() = this != PROFILE
}
