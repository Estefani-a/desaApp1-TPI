package com.example.uniride.presentation.detail

import com.example.uniride.domain.model.TripSchedule
import java.time.Duration
import java.time.LocalDate

/**
 * Minutes between the departure and the estimated arrival the driver loaded ("~35 min" of B3), or
 * `null` when there is no estimate. An arrival earlier than the departure is after midnight.
 */
internal fun TripSchedule.estimatedMinutes(): Int? {
    val arrival = estimatedArrivalTime ?: return null
    val minutes = Duration.between(departureTime, arrival).toMinutes()
    return (if (minutes < 0) minutes + MINUTES_PER_DAY else minutes).toInt().takeIf { it > 0 }
}

/** `AB123CD` → `AB 123 CD`, `ABC123` → `ABC 123`; anything else is shown as it came. */
internal fun formatPlate(plate: String): String {
    val clean = plate.filterNot { it.isWhitespace() }.uppercase()
    return when (clean.length) {
        7 -> "${clean.take(2)} ${clean.substring(2, 5)} ${clean.substring(5)}"
        6 -> "${clean.take(3)} ${clean.substring(3)}"
        else -> plate
    }
}

/** "Martina G." → "Martina": the dialog speaks of the driver by first name. */
internal fun firstNameOf(displayName: String): String = displayName.substringBefore(' ')

/** Which words go before the short date of the chip: today and tomorrow have their own. */
internal enum class DayRelation { TODAY, TOMORROW, OTHER }

internal fun dayRelation(date: LocalDate, today: LocalDate): DayRelation = when (date) {
    today -> DayRelation.TODAY
    today.plusDays(1) -> DayRelation.TOMORROW
    else -> DayRelation.OTHER
}

private const val MINUTES_PER_DAY = 24 * 60L
