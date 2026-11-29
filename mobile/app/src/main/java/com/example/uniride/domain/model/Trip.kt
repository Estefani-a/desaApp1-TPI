package com.example.uniride.domain.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** A trip a driver offers to or from a campus. */
data class Trip(
    val id: TripId,
    val driver: Participant,
    val campus: CampusCode,
    val route: TripRoute,
    val schedule: TripSchedule,
    val totalSeats: Int,
    val availableSeats: Int,
    /** Whole pesos each passenger contributes. */
    val contributionPerSeat: Int,
    val vehicle: TripVehicle,
    val status: TripStatus,
    val updatedAt: Instant,
) {
    fun isDrivenBy(userId: UserId): Boolean = driver.id == userId

    /**
     * The one meaning of "upcoming" for every list that says what is next (Inicio of the driver,
     * "Próximos" of Mis viajes for both modes, the card of the passenger): the trip is `ABIERTO`
     * or `COMPLETO` and it did not leave yet, or it left less than [UPCOMING_GRACE] ago, so its
     * driver can still finish it. A trip is never upcoming and history at the same time.
     */
    fun isUpcomingAt(now: LocalDateTime): Boolean =
        (status == TripStatus.ABIERTO || status == TripStatus.COMPLETO) &&
            !schedule.hasDepartedAt(now.minus(UPCOMING_GRACE))

    companion object {
        /** How long after leaving an unfinished trip still counts as upcoming. */
        val UPCOMING_GRACE: Duration = Duration.ofHours(6)
    }

    /**
     * RNF07 in one place: the plate and the phone of the driver are only for who shares an
     * [ReservationStatus.ACEPTADA] reservation. For anyone else both are taken out, even if the
     * phone has them in Room, so no screen can show them by mistake.
     */
    fun visibleTo(reservationStatus: ReservationStatus?): Trip =
        if (reservationStatus == ReservationStatus.ACEPTADA) {
            this
        } else {
            copy(driver = driver.copy(phone = null), vehicle = vehicle.copy(plate = null))
        }
}

/** Where the trip goes: direction, meeting point at the campus and destination. */
data class TripRoute(
    val direction: Direction,
    val meetingPoint: String,
    val destinationNeighborhood: String,
    val destinationReference: String?,
) {
    /** `IDA`: the trip ends at the campus; `VUELTA`: it starts there. */
    val goesToCampus: Boolean get() = direction == Direction.IDA

    /**
     * Where the trip starts and where it ends, given what is at the campus and what is at the
     * neighborhood: `IDA` goes to the campus, `VUELTA` leaves it. The screens call this instead
     * of repeating the `if` on the direction.
     */
    fun <T> originAndDestination(atCampus: T, atNeighborhood: T): Pair<T, T> =
        if (goesToCampus) atNeighborhood to atCampus else atCampus to atNeighborhood
}

/** When the trip leaves, in the time of Buenos Aires. */
data class TripSchedule(
    val departureDate: LocalDate,
    val departureTime: LocalTime,
    val estimatedArrivalTime: LocalTime?,
) {
    val shift: Shift get() = Shift.of(departureTime)

    fun hasDepartedAt(now: LocalDateTime): Boolean = LocalDateTime.of(departureDate, departureTime).isBefore(now)
}

/** The vehicle as shown on a trip. [plate] is only known to people who travel together (RNF07). */
data class TripVehicle(
    val model: String,
    val color: String,
    val plate: String?,
)

/** What a driver fills in to offer a trip. The rest (driver, vehicle, seats left) is derived. */
data class TripDraft(
    val campus: CampusCode,
    val route: TripRoute,
    val schedule: TripSchedule,
    val totalSeats: Int,
    val contributionPerSeat: Int,
)

/** Filters of the feed (RF03). `null` means "any". */
data class TripFilters(
    val campus: CampusCode? = null,
    val direction: Direction? = null,
    val date: LocalDate? = null,
    val shift: Shift? = null,
) {
    val isEmpty: Boolean get() = this == TripFilters()

    fun matches(trip: Trip): Boolean =
        (campus == null || trip.campus == campus) &&
            (direction == null || trip.route.direction == direction) &&
            (date == null || trip.schedule.departureDate == date) &&
            (shift == null || trip.schedule.shift == shift)
}

/** UADE campus with its predefined meeting points. */
data class Campus(
    val code: CampusCode,
    val name: String,
    val meetingPoints: List<String>,
)
