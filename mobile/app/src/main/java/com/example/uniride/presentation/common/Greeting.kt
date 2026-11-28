package com.example.uniride.presentation.common

import androidx.annotation.StringRes
import com.example.uniride.R
import com.example.uniride.domain.model.Direction
import java.time.LocalTime

/** Greeting of the start of the passenger (B1): "Buen día", "Buenas tardes" or "Buenas noches". */
enum class Greeting(@param:StringRes val withNameRes: Int, @param:StringRes val withoutNameRes: Int) {
    MORNING(R.string.greeting_morning_name, R.string.greeting_morning),
    AFTERNOON(R.string.greeting_afternoon_name, R.string.greeting_afternoon),
    NIGHT(R.string.greeting_night_name, R.string.greeting_night),
    ;

    companion object {
        /** From 06:00 to 12:59 morning, to 19:59 afternoon, the rest (up to 05:59) night. */
        fun of(time: LocalTime): Greeting = when {
            time.hour < 6 -> NIGHT
            time.hour < 13 -> MORNING
            time.hour < 20 -> AFTERNOON
            else -> NIGHT
        }
    }
}

/** First name of "Nicolás Benítez", for the greeting; `null` if there is no name. */
fun firstNameOf(fullName: String?): String? = fullName?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() }

/**
 * Direction the feed shows when the user never chose one (or never saved it): before 14:00 they
 * most likely go to the campus ([Direction.IDA]), later they go home ([Direction.VUELTA], the one
 * of the guide). The segmented control of B1 always has an option chosen.
 */
fun defaultDirectionAt(time: LocalTime): Direction = if (time.hour < 14) Direction.IDA else Direction.VUELTA
