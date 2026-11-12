package com.example.vertice.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.vertice.ui.theme.VERTICETheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class HomeLayoutTest {
    @get:Rule val compose = createComposeRule()
    @Test fun systemAnimationPreferenceProvidesStaticAccessibleNavigationWithoutSwitch() {
        val model = HomeViewModel()
        compose.setContent {
            val state by model.uiState.collectAsState()
            VERTICETheme {
                OrbitalCarousel(state, model::rotatePrevious, model::rotateNext,
                    model::selectSection, model::openSelectedSection, model::settleRotation,
                    animationsDisabled = true)
            }
        }
        compose.onNodeWithTag("orbit").assertDoesNotExist()
        compose.onNodeWithText("Reducir movimiento").assertDoesNotExist()
        compose.onNodeWithContentDescription("Sección siguiente").performClick()
        compose.onNodeWithContentDescription("Abrir Pagos").performClick()
        compose.runOnIdle { assertEquals(VerticeDestination.PAYMENTS, model.uiState.value.destination) }
    }

    @Test fun dragTracksFingerBeyondOldLimitAndReversesContinuously() {
        val model = HomeViewModel()
        compose.setContent {
            val state by model.uiState.collectAsState()
            VERTICETheme {
                OrbitalCarousel(state, model::rotatePrevious, model::rotateNext,
                    model::selectSection, model::openSelectedSection, model::settleRotation,
                    animationsDisabled = false)
            }
        }
        val orbit = compose.onNodeWithTag("orbit")
        orbit.performTouchInput {
            down(Offset(width * .85f, height * .5f))
            moveTo(Offset(width * .65f, height * .5f), 200)
        }
        val first = orbit.fetchSemanticsNode().config[OrbitRotationKey]
        orbit.performTouchInput { moveTo(Offset(width * .25f, height * .5f), 400) }
        val second = orbit.fetchSemanticsNode().config[OrbitRotationKey]
        assertTrue("El giro sigue el dedo más allá de 55 grados", second > 70f)
        assertTrue(second > first)
        orbit.performTouchInput { moveTo(Offset(width * .35f, height * .5f), 200) }
        val reversed = orbit.fetchSemanticsNode().config[OrbitRotationKey]
        assertTrue(reversed < second && reversed > first)
        orbit.performTouchInput { up() }
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(VerticeDestination.PAYMENTS, model.uiState.value.selectedSection) }
        orbit.assertExists()
        compose.onNodeWithText("Reducir movimiento").assertDoesNotExist()
    }

    @Test fun narrowLayoutWithLargeTextKeepsSelectionAndOpeningAccessibleWithoutOverlap() {
        var selected: VerticeDestination? = null
        var opened = false
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 1.8f)) {
                VERTICETheme {
                    Box(Modifier.width(320.dp).height(600.dp).verticalScroll(rememberScrollState())) {
                        OrbitalCarousel(HomeUiState(), {}, {}, { selected = it }, { opened = true }, {})
                    }
                }
            }
        }
        compose.onNodeWithTag("orbit").assertDoesNotExist()
        compose.onNodeWithContentDescription("Seleccionar Gas").assertDoesNotExist()
        compose.onNodeWithTag("central-card").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(opened) }
        compose.onNodeWithContentDescription("Elegir sección").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Seleccionar Gas").performClick()
        compose.runOnIdle { assertEquals(VerticeDestination.GAS, selected) }
    }
}
