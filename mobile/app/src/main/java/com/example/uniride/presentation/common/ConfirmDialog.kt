package com.example.uniride.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight

/**
 * The confirmation dialog of the app: a [title], a [message] and two text buttons, [dismiss] on
 * the left (keeps things as they were) and [confirm] on the right (does it). Closing it by tapping
 * outside or going back is [onDismiss]. [iconRes] adds the decorative icon above the title and
 * [emphasizeButtons] draws both buttons in bold, as the guide does for the logout.
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    dismiss: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    emphasizeButtons: Boolean = false,
) {
    val weight = if (emphasizeButtons) FontWeight.Bold else null
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        icon = iconRes?.let { res -> { Icon(painter = painterResource(res), contentDescription = null) } },
        title = { Text(title) },
        text = { Text(message) },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = dismiss, fontWeight = weight) }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(text = confirm, fontWeight = weight) }
        },
    )
}
