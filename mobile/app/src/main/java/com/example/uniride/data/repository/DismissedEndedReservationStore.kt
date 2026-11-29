package com.example.uniride.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.uniride.domain.model.ReservationId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Reservations that ended for the passenger (rejected, or on a trip the driver cancelled) whose
 * card of the Inicio the passenger already closed with "Buscar otros viajes". Same approach as
 * [ReservationRejectionStore]: DataStore, so it survives restarts without changing the Room schema,
 * and it is wiped with the rest of the preferences when the session ends.
 */
class DismissedEndedReservationStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    fun observe(): Flow<Set<ReservationId>> =
        dataStore.data.map { prefs -> prefs[KEY].orEmpty().mapTo(HashSet(), ::ReservationId) }.distinctUntilChanged()

    suspend fun add(reservationId: ReservationId) {
        dataStore.edit { prefs -> prefs[KEY] = prefs[KEY].orEmpty() + reservationId.value }
    }

    private companion object {
        val KEY = stringSetPreferencesKey("dismissed_ended_reservations")
    }
}
