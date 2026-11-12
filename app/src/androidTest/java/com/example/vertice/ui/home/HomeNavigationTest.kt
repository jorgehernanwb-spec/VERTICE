package com.example.vertice.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.*
import com.example.vertice.MainActivity
import org.junit.Rule
import org.junit.Test

class HomeNavigationTest {
    private fun pressSystemBack() {
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }
    @Test
    fun settingsReusesGasAndPaymentConfigurationDialogs() {
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Horarios de Gas"))
        compose.onNodeWithText("Horarios de Gas").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Aviso preventivo").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Aviso preventivo").assertIsDisplayed()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Cancelar") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        pressSystemBack()
        compose.waitUntil(10_000) { compose.activity.hasWindowFocus() }
        pressSystemBack()
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Horarios de Pagos"))
        compose.onNodeWithText("Horarios de Pagos").performClick()
        compose.onNode(hasText("Horarios de Pagos") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNode(hasText("Configurar Toteat") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("Hora (HH:mm)").assertIsDisplayed()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Cancelar") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        pressSystemBack()
        compose.waitUntil(10_000) { compose.activity.hasWindowFocus() }
        compose.onNodeWithContentDescription("Ir a Inicio").performClick()
    }
    @Test
    fun unifiedHistoryAndSettingsLeadBackToOriginAndReuseProviderAdministration() {
        compose.onNodeWithContentDescription("Ir a Historial").performClick()
        compose.onNodeWithText("Historial").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.onNodeWithText("Ajustes").assertIsDisplayed()
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Horarios de Pedidos"))
        compose.onNodeWithText("Horarios de Pedidos").performClick()
        compose.onNodeWithTag("orders-list").performScrollToNode(hasText("Agregar proveedor"))
        compose.onNodeWithText("Agregar proveedor").assertIsDisplayed()
        pressSystemBack()
        compose.onNodeWithText("Ajustes").assertIsDisplayed()
        pressSystemBack()
        compose.onNodeWithText("Historial").assertIsDisplayed()
    }
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun opensAllSectionsAndReturnsHome() {
        compose.onNodeWithText("VÉRTICE").assertIsDisplayed()
        for (title in listOf("Pedidos", "Pagos", "Gas")) {
            compose.onNodeWithContentDescription("Elegir sección").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Seleccionar $title").performClick()
            compose.onNodeWithTag("central-card").performScrollTo().performClick()
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithContentDescription("Ir a Inicio").performClick()
            compose.onNodeWithText("Inicio").assertIsDisplayed()
        }
    }

    @Test
    fun selectedSectionSurvivesActivityRecreation() {
        compose.onNodeWithContentDescription("Elegir sección").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Seleccionar Gas").performClick()
        compose.onNodeWithTag("central-card").performScrollTo().performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Gas").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ir a Inicio").performClick()
        compose.onNodeWithText("Inicio").assertIsDisplayed()
    }

    @Test
    fun arrowsWrapAndCentralCardOpensSelectedSection() {
        compose.onNodeWithContentDescription("Sección anterior").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Abrir Gas").assertIsDisplayed()
        compose.onNodeWithContentDescription("Sección siguiente").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Abrir Pedidos").assertIsDisplayed()
        compose.onNodeWithContentDescription("Sección siguiente").performClick()
        compose.onNodeWithTag("central-card").performScrollTo().performClick()
        compose.onNodeWithText("Pagos").assertIsDisplayed()
    }

    @Test
    fun swipesRotateBothWays() {
        compose.onNodeWithTag("orbit").performScrollTo().performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription("Abrir Pagos").assertIsDisplayed()
        compose.onNodeWithTag("orbit").performTouchInput { swipeRight() }
        compose.onNodeWithContentDescription("Abrir Pedidos").assertIsDisplayed()
    }

    @Test
    fun motionControlIsAbsentAndSelectionSurvivesRecreation() {
        compose.onNodeWithText("Reducir movimiento").assertDoesNotExist()
        compose.onNodeWithContentDescription("Reducir movimiento").assertDoesNotExist()
        compose.onNodeWithContentDescription("Elegir sección").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Seleccionar Gas").performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Reducir movimiento").assertDoesNotExist()
        compose.onNodeWithTag("central-card").performScrollTo().performClick()
        compose.onNodeWithText("Gas").assertIsDisplayed()
    }
}
