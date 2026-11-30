package com.example.uniride.presentation.auth.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.uniride.R
import com.example.uniride.presentation.common.LocalAppSnackbar

/**
 * "Abrir app de correo" of A5 and A8: opens the mail app of the phone. It is done from the Route
 * (the ViewModel does not know the `Context`). Without a mail app it says so in the snackbar.
 */
@Composable
fun rememberOpenEmailApp(): () -> Unit {
    val context = LocalContext.current
    val snackbar = LocalAppSnackbar.current
    val missingMessage = stringResource(R.string.auth_open_mail_app_missing)
    return remember(context, snackbar, missingMessage) {
        {
            if (!context.openEmailApp()) snackbar?.show(missingMessage)
        }
    }
}

private fun Context.openEmailApp(): Boolean {
    val intent = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_APP_EMAIL)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
