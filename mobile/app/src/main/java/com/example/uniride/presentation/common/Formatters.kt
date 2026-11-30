package com.example.uniride.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.uniride.R
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Formats of dates, times and money in Spanish of Argentina. Pure functions, so they can be
 * tested without a device; the composable wrappers only add the strings of strings.xml.
 */

val SpanishArgentina: Locale = Locale.forLanguageTag("es-AR")

/** Business time zone of the API (docs/API.md §1). */
val BusinessZone: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")

private val TimeFormatter = DateTimeFormatter.ofPattern("HH:mm", SpanishArgentina)
private val ShortDateFormatter = DateTimeFormatter.ofPattern("EEE d/MM", SpanishArgentina)

/**
 * The "today" of a state a ViewModel did not fill in yet (its first frame, previews, tests). The
 * ViewModels always put the real one, from their injected `Clock`; screens never ask the system.
 */
val UnknownToday: LocalDate = LocalDate.of(1970, 1, 1)

/** `22:15`. */
fun formatTime(time: LocalTime): String = time.format(TimeFormatter)

/** `jue 20/11`, without the dots some JDKs add to the abbreviations. */
fun formatDayMonth(date: LocalDate): String = date.format(ShortDateFormatter).replace(".", "")

/** `mar 29/09`, the date of the header of the start (B1). */
fun formatShortDate(date: LocalDate): String = date.format(ShortDateFormatter).replace(".", "")

/** `$3.500`, as in the guide. Amounts are whole pesos (docs/API.md §1). */
fun formatMoney(pesos: Int): String = "$" + NumberFormat.getIntegerInstance(SpanishArgentina).format(pesos)

/** `4,8`. */
fun formatRating(rating: Double): String = String.format(SpanishArgentina, "%.1f", rating)

/** `Hoy`, `Mañana` or `jue 20/11`. */
@Composable
fun dateLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.common_today)
    today.plusDays(1) -> stringResource(R.string.common_tomorrow)
    else -> formatDayMonth(date)
}

/** `+5491155550001` -> `11 5555-0001` as the guide; any other shape is shown as it came. */
fun formatPhone(phone: String): String {
    val digits = phone.filter(Char::isDigit)
    val national = when {
        digits.startsWith("549") && digits.length == 13 -> digits.drop(3)
        digits.startsWith("54") && digits.length == 12 -> digits.drop(2)
        digits.length == 10 -> digits
        else -> return phone
    }
    return "${national.take(2)} ${national.substring(2, 6)}-${national.substring(6)}"
}
