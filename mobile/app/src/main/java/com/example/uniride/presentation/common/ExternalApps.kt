package com.example.uniride.presentation.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/*
 * Hand-offs to other apps (RF04): there is no chat inside UniRide, the driver and the passenger
 * talk by phone or WhatsApp. Each one returns `false` if the device has no app for it, so the
 * screen can say so; the three screens that offer contact use these instead of their own copy.
 */

/** Opens the dialer with [phone] typed in; the user still has to press "call". */
fun Context.openDialer(phone: String): Boolean =
    startIfAvailable(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))

/** Opens a WhatsApp chat with [phone] (only its digits count). */
fun Context.openWhatsApp(phone: String): Boolean =
    startIfAvailable(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${phone.filter(Char::isDigit)}")))

private fun Context.startIfAvailable(intent: Intent): Boolean =
    try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
