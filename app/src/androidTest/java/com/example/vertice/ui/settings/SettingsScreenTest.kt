package com.example.vertice.ui.settings

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.vertice.domain.model.*
import com.example.vertice.ui.theme.VERTICETheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()
    @Test fun deniedPermissionsAreExplicitAndConfigurationDelegatesToExistingModule() {
        var target: RecordCategory? = null
        val overview = SettingsOverview(DevicePermissions(false, false), listOf(
            ReminderStatus("pay", RecordCategory.PAYMENTS, "Toteat", ReminderState.CONFIGURATION, "Horario por configurar")))
        compose.setContent { VERTICETheme { SettingsScreen(SettingsUiState(overview, false), { target = it }) } }
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Notificaciones: bloqueadas"))
        compose.onNodeWithText("Notificaciones: bloqueadas").assertIsDisplayed()
        compose.onNodeWithText("Alarmas exactas: no disponibles").assertIsDisplayed()
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Horarios de Pagos"))
        compose.onNodeWithText("Horarios de Pagos").performClick()
        compose.runOnIdle { assertEquals(RecordCategory.PAYMENTS, target) }
    }
    @Test fun pendingVerificationDoesNotShowOldPermissionAsGranted() {
        compose.setContent { VERTICETheme {
            SettingsScreen(SettingsUiState(SettingsOverview(DevicePermissions(true, true), emptyList()), true), {})
        } }
        compose.onNodeWithText("Notificaciones: permitidas").assertDoesNotExist()
        compose.onNodeWithText("Comprobando permisos y programación…").assertIsDisplayed()
    }
}
