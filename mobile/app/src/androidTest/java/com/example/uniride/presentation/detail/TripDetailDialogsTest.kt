package com.example.uniride.presentation.detail

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.uniride.R
import com.example.uniride.domain.usecase.reservation.TripDetail
import com.example.uniride.domain.validation.SeatRequestDecision
import com.example.uniride.presentation.common.PreviewData
import com.example.uniride.presentation.theme.UniRideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** B3a "¿Solicitar un asiento?" and B3c "Este viaje ya no tiene lugares": texts and buttons. */
@RunWith(AndroidJUnit4::class)
class TripDetailDialogsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<TripDetailAction>()

    private val detail = TripDetail(
        trip = PreviewData.trip,
        myReservation = null,
        isDriver = false,
        seatRequest = SeatRequestDecision.ALLOWED,
        hasStarted = false,
        isPendingSync = false,
        rejection = null,
    )

    private fun string(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    @Test
    fun confirmarLaSolicitudDiceElAporteYPideLaAccion() {
        rule.setContent { UniRideTheme { ConfirmRequestDialog(detail = detail, onAction = { actions += it }) } }

        rule.onNodeWithText(string(R.string.detail_request_confirm_title)).assertExists()
        rule.onNodeWithText(string(R.string.detail_request_confirm_message, "Lucía", "$3.500")).assertExists()

        rule.onNodeWithText(string(R.string.detail_request_confirm)).performClick()
        rule.onNodeWithText(string(R.string.detail_request_cancel)).performClick()

        assertEquals(listOf(TripDetailAction.ConfirmRequest, TripDetailAction.DismissRequest), actions)
    }

    @Test
    fun sinPlazasSoloOfreceVerOtrosViajes() {
        rule.setContent { UniRideTheme { NoSeatsDialog(onAction = { actions += it }) } }

        rule.onNodeWithText(string(R.string.detail_no_seats_title)).assertExists()
        rule.onNodeWithText(string(R.string.detail_no_seats_message)).assertExists()

        rule.onNodeWithText(string(R.string.detail_no_seats_action)).performClick()

        assertEquals(listOf(TripDetailAction.ViewOtherTrips), actions)
    }
}
