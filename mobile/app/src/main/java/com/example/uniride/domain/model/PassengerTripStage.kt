package com.example.uniride.domain.model

/**
 * Where a trip stands for the passenger who asked for a seat on it (RF04). It is the one
 * classification that Inicio (B4, B5, B7) and Mi viaje (B6) share, so both always say the same
 * thing about the same trip. [of] holds the priorities; the screens only map each stage to a chip,
 * a stepper step and a text.
 */
enum class PassengerTripStage {
    /** B4: the request waits for the driver. */
    PENDING,

    /** B5: the seat is confirmed and the trip did not leave yet. */
    CONFIRMED,

    /** The seat is confirmed and the trip already left. */
    IN_TRIP,

    /** The seat was confirmed and the trip was finished. */
    FINISHED,

    /** The trip was finished while the request was never answered: there was no seat to travel on. */
    FINISHED_UNANSWERED,

    /** B7: the driver did not accept the request. */
    REJECTED,

    /** The passenger cancelled the reservation. */
    CANCELLED,

    /** The driver cancelled the whole trip. */
    TRIP_CANCELLED,

    /** The user has no reservation on the trip (for example it was never sent): only the trip. */
    NONE,
    ;

    /** The trip is over for the passenger, who is offered other trips instead of a cancel. */
    val isEnded: Boolean
        get() = this == REJECTED || this == CANCELLED || this == TRIP_CANCELLED || this == FINISHED_UNANSWERED

    companion object {
        /**
         * Priorities, first match wins:
         * 1. no reservation: [NONE];
         * 2. the driver rejected the request: [REJECTED]. It came first and is the real reason the
         *    passenger has no seat, even if the trip was cancelled later;
         * 3. the driver cancelled the trip: [TRIP_CANCELLED]. A cancelled trip cancels its
         *    reservations too, so this goes before the passenger's own cancel: it is the reason;
         * 4. the passenger cancelled the reservation: [CANCELLED];
         * 5. the trip was finished: [FINISHED], or [FINISHED_UNANSWERED] if nobody answered the request;
         * 6. an unanswered request: [PENDING]; an accepted one: [IN_TRIP] if the trip left,
         *    otherwise [CONFIRMED].
         */
        fun of(tripStatus: TripStatus, reservationStatus: ReservationStatus?, hasStarted: Boolean): PassengerTripStage {
            if (reservationStatus == null) return NONE
            return when {
                reservationStatus == ReservationStatus.RECHAZADA -> REJECTED
                tripStatus == TripStatus.CANCELADO -> TRIP_CANCELLED
                reservationStatus == ReservationStatus.CANCELADA -> CANCELLED
                tripStatus == TripStatus.FINALIZADO ->
                    if (reservationStatus == ReservationStatus.PENDIENTE) FINISHED_UNANSWERED else FINISHED
                reservationStatus == ReservationStatus.PENDIENTE -> PENDING
                hasStarted -> IN_TRIP
                else -> CONFIRMED
            }
        }
    }
}
