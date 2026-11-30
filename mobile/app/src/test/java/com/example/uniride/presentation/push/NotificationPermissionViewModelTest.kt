package com.example.uniride.presentation.push

import app.cash.turbine.test
import com.example.uniride.R
import com.example.uniride.data.datastore.NotificationPermissionDataStore
import com.example.uniride.data.push.InMemoryNotificationPromptTrigger
import com.example.uniride.domain.repository.NotificationPromptReason
import com.example.uniride.domain.usecase.push.ConsumeNotificationPromptUseCase
import com.example.uniride.domain.usecase.push.MarkNotificationPermissionPromptedUseCase
import com.example.uniride.domain.usecase.push.ObserveNotificationPermissionPromptedUseCase
import com.example.uniride.domain.usecase.push.ObservePendingNotificationPromptUseCase
import com.example.uniride.fake.InMemoryPreferencesDataStore
import com.example.uniride.fake.MainDispatcherRule
import com.example.uniride.presentation.common.AppMessages
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class NotificationPermissionViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        dataStore: InMemoryPreferencesDataStore = InMemoryPreferencesDataStore(),
        trigger: InMemoryNotificationPromptTrigger = InMemoryNotificationPromptTrigger(),
        appMessages: AppMessages = AppMessages(),
    ): NotificationPermissionViewModel {
        val repository = NotificationPermissionDataStore(dataStore)
        return NotificationPermissionViewModel(
            observePrompted = ObserveNotificationPermissionPromptedUseCase(repository),
            observePendingPrompt = ObservePendingNotificationPromptUseCase(trigger),
            markPrompted = MarkNotificationPermissionPromptedUseCase(repository),
            consumePrompt = ConsumeNotificationPromptUseCase(trigger),
            appMessages = appMessages,
        )
    }

    @Test
    fun `no muestra el aviso al abrir si no hubo evento contextual`() = runTest {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertNull(awaitItem().pendingReason)
        }
    }

    @Test
    fun `confirmar consume el evento, marca el dispositivo y solicita el permiso del sistema`() = runTest {
        val trigger = InMemoryNotificationPromptTrigger()
        val viewModel = createViewModel(trigger = trigger)

        viewModel.uiState.test {
            assertNull(awaitItem().pendingReason)

            trigger.request(NotificationPromptReason.SEAT_REQUESTED)
            assertEquals(NotificationPromptReason.SEAT_REQUESTED, awaitItem().pendingReason)

            viewModel.effects.test {
                viewModel.onAction(NotificationPermissionAction.Confirm)
                assertEquals(NotificationPermissionEffect.LaunchSystemRequest, awaitItem())
            }
            assertNull(awaitItem().pendingReason)
        }
    }

    @Test
    fun `descartar el aviso marca el dispositivo y publica el mensaje en el shell`() = runTest {
        val trigger = InMemoryNotificationPromptTrigger()
        val appMessages = AppMessages()
        val viewModel = createViewModel(trigger = trigger, appMessages = appMessages)

        viewModel.uiState.test {
            assertNull(awaitItem().pendingReason)

            trigger.request(NotificationPromptReason.TRIP_PUBLISHED)
            assertEquals(NotificationPromptReason.TRIP_PUBLISHED, awaitItem().pendingReason)

            appMessages.messages.test {
                viewModel.onAction(NotificationPermissionAction.Dismiss)
                assertEquals(R.string.push_permission_declined, awaitItem())
            }
            assertNull(awaitItem().pendingReason)
        }
    }

    @Test
    fun `rechazar en el dialogo del sistema publica el aviso de rechazo`() = runTest {
        val appMessages = AppMessages()
        val viewModel = createViewModel(appMessages = appMessages)

        appMessages.messages.test {
            viewModel.onAction(NotificationPermissionAction.SystemResult(granted = false))
            assertEquals(R.string.push_permission_declined, awaitItem())
        }
    }

    @Test
    fun `conceder el permiso en el dialogo del sistema no publica aviso de rechazo`() = runTest {
        val appMessages = AppMessages()
        val viewModel = createViewModel(appMessages = appMessages)

        appMessages.messages.test {
            viewModel.onAction(NotificationPermissionAction.SystemResult(granted = true))
            expectNoEvents()
        }
    }

    @Test
    fun `si el dispositivo ya fue consultado ignora nuevos eventos contextuales`() = runTest {
        val dataStore = InMemoryPreferencesDataStore()
        NotificationPermissionDataStore(dataStore).markPrompted()
        val trigger = InMemoryNotificationPromptTrigger()
        trigger.request(NotificationPromptReason.SEAT_REQUESTED)

        val viewModel = createViewModel(dataStore = dataStore, trigger = trigger)

        viewModel.uiState.test {
            assertNull(awaitItem().pendingReason)
        }
    }

    @Test
    fun `cuando el permiso ya esta concedido o no aplica consume el evento sin bloquear`() = runTest {
        val trigger = InMemoryNotificationPromptTrigger()
        val viewModel = createViewModel(trigger = trigger)

        viewModel.uiState.test {
            assertNull(awaitItem().pendingReason)

            trigger.request(NotificationPromptReason.SEAT_REQUESTED)
            assertEquals(NotificationPromptReason.SEAT_REQUESTED, awaitItem().pendingReason)

            viewModel.onAction(NotificationPermissionAction.AlreadyGrantedOrNotRequired)
            assertNull(awaitItem().pendingReason)
        }
    }
}
