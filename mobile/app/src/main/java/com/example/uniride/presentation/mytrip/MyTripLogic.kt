package com.example.uniride.presentation.mytrip

import androidx.annotation.StringRes
import com.example.uniride.R
import com.example.uniride.domain.model.ReservationStatus
import com.example.uniride.domain.model.TripStatus
import com.example.uniride.domain.model.TripVehicle
import com.example.uniride.domain.usecase.reservation.TripDetail
import com.example.uniride.presentation.common.StatusTone
import com.example.uniride.presentation.common.TripProgressStep

/** What B6 Mi viaje tells the passenger about the trip, from the reservation and the trip (RF04). */
internal enum class MyTripKind(
    @param:StringRes val chipRes: Int?,
    val chipTone: StatusTone?,
    /** Stage of the stepper; `null` when the trip is over for the passenger and there is no progress to show. */
    val step: TripProgressStep?,
) {
    PENDING(R.string.passenger_home_chip_pending, StatusTone.WARNING, TripProgressStep.REQUESTED),
    CONFIRMED(R.string.passenger_home_chip_confirmed, StatusTone.POSITIVE, TripProgressStep.CONFIRMED),
    IN_TRIP(R.string.progress_in_trip, StatusTone.INFO, TripProgressStep.IN_TRIP),
    FINISHED(R.string.progress_finished, StatusTone.NEUTRAL, TripProgressStep.FINISHED),
    REJECTED(R.string.passenger_home_chip_rejected, StatusTone.NEGATIVE, null),
    CANCELLED(R.string.reservation_status_cancelada, StatusTone.NEUTRAL, null),
    TRIP_CANCELLED(R.string.passenger_home_chip_cancelled, StatusTone.NEGATIVE, null),

    /** The user has no reservation on the trip (for example it was never sent): only the trip, without chip. */
    NONE(null, null, null),
    ;

    /** The trip is over for the passenger: the screen offers other trips instead of the cancel. */
    val isEnded: Boolean get() = this == REJECTED || this == CANCELLED || this == TRIP_CANCELLED
}

/** A reservation answered by the driver or cancelled by the user wins over the state of the trip. */
internal fun TripDetail.myTripKind(): MyTripKind {
    val status = myReservation?.status ?: return MyTripKind.NONE
    return when {
        status == ReservationStatus.RECHAZADA -> MyTripKind.REJECTED
        status == ReservationStatus.CANCELADA -> MyTripKind.CANCELLED
        trip.status == TripStatus.CANCELADO -> MyTripKind.TRIP_CANCELLED
        status == ReservationStatus.PENDIENTE -> MyTripKind.PENDING
        trip.status == TripStatus.FINALIZADO -> MyTripKind.FINISHED
        hasStarted -> MyTripKind.IN_TRIP
        else -> MyTripKind.CONFIRMED
    }
}

/** RNF07: the plate and the phone of the driver are only for who shares an accepted reservation. */
internal val TripDetail.isAccepted: Boolean get() = myReservation?.status == ReservationStatus.ACEPTADA

/** The vehicle as the screen may show it: the plate only with an accepted reservation, even if Room has it. */
internal fun TripDetail.visibleVehicle(): TripVehicle =
    if (isAccepted) trip.vehicle else trip.vehicle.copy(plate = null)

/** Phone to call or write to; `null` unless the reservation is accepted and the phone is known. */
internal fun TripDetail.contactPhone(): String? =
    trip.driver.phone?.takeIf { isAccepted && it.isNotBlank() }

/** `+5491155550001` -> `11 5555-0001` as the guide; any other shape is shown as it came. */
internal fun formatPhone(phone: String): String {
    val digits = phone.filter(Char::isDigit)
    val national = when {
        digits.startsWith("549") && digits.length == 13 -> digits.drop(3)
        digits.startsWith("54") && digits.length == 12 -> digits.drop(2)
        digits.length == 10 -> digits
        else -> return phone
    }
    return "${national.take(2)} ${national.substring(2, 6)}-${national.substring(6)}"
}
