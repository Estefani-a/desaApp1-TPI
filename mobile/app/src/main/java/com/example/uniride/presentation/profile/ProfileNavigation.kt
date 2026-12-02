package com.example.uniride.presentation.profile

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** D1 Perfil y cierre de sesión (RF01). */
@Serializable
data object ProfileRoute

/**
 * D2 Editar perfil y vehículo (RF01). It is not a tab: it opens on top of the one the user was
 * in (Perfil, or Inicio from "Cargá tu vehículo") and the bars are hidden.
 */
@Serializable
data object EditProfileRoute

/**
 * Profile screen slot (RF01). Exists so instrumented tests, which have no Hilt, can replace
 * [ProfileRoute] with a plain composable; the app always uses [DefaultProfileContent]. It gets
 * what D1 needs to open D2.
 */
typealias ProfileContent = @Composable (onEditProfile: () -> Unit) -> Unit

val DefaultProfileContent: ProfileContent = { onEditProfile ->
    ProfileRoute(onEditProfile = onEditProfile)
}

fun NavGraphBuilder.profileGraph(
    navController: NavController,
    profileContent: ProfileContent = DefaultProfileContent,
) {
    composable<ProfileRoute> {
        profileContent { navController.navigate(EditProfileRoute) }
    }
    composable<EditProfileRoute> {
        EditProfileRoute(onBack = { navController.popBackStack() })
    }
}
