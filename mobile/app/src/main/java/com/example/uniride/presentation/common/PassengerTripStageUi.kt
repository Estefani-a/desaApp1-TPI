package com.example.uniride.presentation.common

import androidx.annotation.StringRes
import com.example.uniride.R
import com.example.uniride.domain.model.PassengerTripStage

/*
 * How each [PassengerTripStage] looks: the chip (text and tone) and the stage of the stepper. The
 * Inicio card and Mi viaje both read these, so the same trip has the same chip in both.
 */

/** Text of the status chip; `null` when there is no reservation and so nothing to say. */
@get:StringRes
val PassengerTripStage.chipRes: Int?
    get() = when (this) {
        PassengerTripStage.PENDING -> R.string.passenger_home_chip_pending
        PassengerTripStage.CONFIRMED -> R.string.passenger_home_chip_confirmed
        PassengerTripStage.IN_TRIP -> R.string.progress_in_trip
        PassengerTripStage.FINISHED, PassengerTripStage.FINISHED_UNANSWERED -> R.string.progress_finished
        PassengerTripStage.REJECTED -> R.string.passenger_home_chip_rejected
        PassengerTripStage.CANCELLED -> R.string.reservation_status_cancelada
        PassengerTripStage.TRIP_CANCELLED -> R.string.passenger_home_chip_cancelled
        PassengerTripStage.NONE -> null
    }

/** Tone of the status chip; `null` exactly when [chipRes] is. */
val PassengerTripStage.chipTone: StatusTone?
    get() = when (this) {
        PassengerTripStage.PENDING -> StatusTone.WARNING
        PassengerTripStage.CONFIRMED -> StatusTone.POSITIVE
        PassengerTripStage.IN_TRIP -> StatusTone.INFO
        PassengerTripStage.FINISHED, PassengerTripStage.FINISHED_UNANSWERED, PassengerTripStage.CANCELLED -> StatusTone.NEUTRAL
        PassengerTripStage.REJECTED, PassengerTripStage.TRIP_CANCELLED -> StatusTone.NEGATIVE
        PassengerTripStage.NONE -> null
    }

/** Stage of the stepper; `null` when the trip is over for the passenger and there is no progress to show. */
val PassengerTripStage.step: TripProgressStep?
    get() = when (this) {
        PassengerTripStage.PENDING -> TripProgressStep.REQUESTED
        PassengerTripStage.CONFIRMED -> TripProgressStep.CONFIRMED
        PassengerTripStage.IN_TRIP -> TripProgressStep.IN_TRIP
        PassengerTripStage.FINISHED -> TripProgressStep.FINISHED
        PassengerTripStage.REJECTED, PassengerTripStage.CANCELLED, PassengerTripStage.TRIP_CANCELLED,
        PassengerTripStage.FINISHED_UNANSWERED, PassengerTripStage.NONE,
        -> null
    }
