package com.example.uniride.presentation.auth

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navDeepLink
import com.example.uniride.presentation.auth.activate.ActivateAccountRoute as ActivateAccountScreenRoute
import com.example.uniride.presentation.auth.checkemail.CheckEmailRoute as CheckEmailScreenRoute
import com.example.uniride.presentation.auth.login.LoginRoute as LoginScreenRoute
import com.example.uniride.presentation.auth.register.RegisterRoute as RegisterScreenRoute
import com.example.uniride.presentation.auth.resetpassword.ForgotPasswordRoute as ForgotPasswordScreenRoute
import com.example.uniride.presentation.auth.resetpassword.ResetPasswordRoute as ResetPasswordScreenRoute
import com.example.uniride.presentation.navigation.MainGraphRoute
import kotlinx.serialization.Serializable

/** Subgraph of RF01: everything that happens without a session. */
@Serializable
data object AuthGraphRoute

/** A2 Login: start of the app without a session (the Figma has no welcome screen). */
@Serializable
data object LoginRoute

/** A3 Registro (datos de acceso) and A4 (perfil): one destination, the step lives in RegisterUiState. */
@Serializable
data object RegisterRoute

/**
 * A5 Verificá tu correo after registering, or after the activation mail was sent again from A2d
 * (CONVENCIONES §7.6). It only carries the [email]: whoever navigates here has already sent the mail,
 * so the screen starts its countdown to send it again.
 */
@Serializable
data class CheckEmailRoute(val email: String = "")

/** A7 Recuperar contraseña (and A8, the same destination once the mail is sent): asks for the email. */
@Serializable
data object ForgotPasswordRoute

/** A9 Nueva contraseña. Opened from the reset link of the email, which brings [resetCode] (docs/API.md §8). */
@Serializable
data class ResetPasswordRoute(val resetCode: String)

/** A6 Cuenta activada. Opened from the activation link of the email, which brings [activationCode] (docs/API.md §8). */
@Serializable
data class ActivateAccountRoute(val activationCode: String)

/**
 * Login screen slot (A2, RF01). Exists so instrumented tests, which have no Hilt, can replace
 * [LoginScreenRoute] with a plain composable; the app always uses [DefaultLoginContent].
 */
typealias LoginContent = @Composable (
    onForgotPasswordClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onActivationResent: (email: String) -> Unit,
    onLoginSuccess: () -> Unit,
) -> Unit

val DefaultLoginContent: LoginContent =
    { onForgotPasswordClick, onRegisterClick, onActivationResent, onLoginSuccess ->
        LoginScreenRoute(
            onForgotPasswordClick = onForgotPasswordClick,
            onRegisterClick = onRegisterClick,
            onActivationResent = onActivationResent,
            onLoginSuccess = onLoginSuccess,
        )
    }

fun NavGraphBuilder.authGraph(
    navController: NavController,
    loginContent: LoginContent = DefaultLoginContent,
) {
    navigation<AuthGraphRoute>(startDestination = LoginRoute) {
        composable<LoginRoute> {
            loginContent(
                { navController.navigate(ForgotPasswordRoute) },
                { navController.navigate(RegisterRoute) },
                // A2d: "Reenviar enlace" sends the mail from the login and then opens A5
                { email -> navController.navigate(CheckEmailRoute(email = email)) },
                { navController.navigateToMain() },
            )
        }
        composable<RegisterRoute> {
            RegisterScreenRoute(
                onBack = { navController.popBackStack() },
                onLoginClick = {
                    if (!navController.popBackStack<LoginRoute>(inclusive = false)) {
                        navController.navigate(LoginRoute) {
                            popUpTo<RegisterRoute> { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                onRegistered = { email ->
                    navController.navigate(CheckEmailRoute(email = email)) {
                        popUpTo<RegisterRoute> { inclusive = true }
                    }
                },
            )
        }
        composable<CheckEmailRoute> {
            CheckEmailScreenRoute(
                onBack = { navController.popBackStack() },
                onGoToLogin = {
                    navController.navigate(LoginRoute) {
                        popUpTo<LoginRoute> { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<ForgotPasswordRoute> {
            ForgotPasswordScreenRoute(
                onBack = { navController.popBackStack() },
                onBackToLogin = {
                    if (!navController.popBackStack<LoginRoute>(inclusive = false)) {
                        navController.navigate(LoginRoute) {
                            popUpTo<ForgotPasswordRoute> { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }
        composable<ResetPasswordRoute>(
            deepLinks = listOf(
                navDeepLink { uriPattern = "uniride://reset-password?token={resetCode}" },
            ),
        ) {
            ResetPasswordScreenRoute(
                onGoToLogin = {
                    navController.navigate(LoginRoute) {
                        popUpTo<LoginRoute> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onRequestNewLink = {
                    navController.navigate(ForgotPasswordRoute) {
                        popUpTo<ResetPasswordRoute> { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<ActivateAccountRoute>(
            deepLinks = listOf(
                navDeepLink { uriPattern = "uniride://activate?token={activationCode}" },
            ),
        ) {
            ActivateAccountScreenRoute(
                onActivated = { navController.navigateToMain() },
                onGoToLogin = {
                    navController.navigate(LoginRoute) {
                        popUpTo<LoginRoute> { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}

/** After login or activation: goes to the main area and removes the auth screens. */
private fun NavController.navigateToMain() {
    navigate(MainGraphRoute) {
        popUpTo<AuthGraphRoute> { inclusive = true }
    }
}
