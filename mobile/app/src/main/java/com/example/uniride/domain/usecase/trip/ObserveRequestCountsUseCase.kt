package com.example.uniride.domain.usecase.trip

import com.example.uniride.domain.model.TripId
import com.example.uniride.domain.repository.ReservationRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** Requests waiting for the driver's answer, counted by trip (Inicio of the driver). */
class ObserveRequestCountsUseCase @Inject constructor(
    private val reservationRepository: ReservationRepository,
) {
    operator fun invoke(): Flow<Map<TripId, Int>> = reservationRepository.observePendingRequestCounts()
}
