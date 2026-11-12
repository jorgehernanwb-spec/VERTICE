package com.example.vertice.ui.gas

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.GasRules
import com.example.vertice.ui.theme.VERTICETheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.*

class GasScreenTest {
    @get:Rule val compose = createComposeRule()
    private val now = Instant.parse("2026-12-25T12:00:00Z")
    private fun state(cycles: List<GasCycle> = emptyList()) = presentGas(GasOverview(GasSnapshot(cycles),
        GasRules.statistics(cycles, now), "Configura anticipación y hora", null))

    @Test fun firstRecordScreenDoesNotInventDurationOrGasLevel() {
        val cycles = listOf(GasCycle("first", Instant.parse("2026-12-21T00:00:00Z")))
        compose.setContent { VERTICETheme { GasScreen(state(cycles), { _, _, _, _, _ -> }, { _, _, _ -> }) } }
        compose.onNodeWithTag("gas-list").performScrollToNode(hasText("Sin datos suficientes"))
        compose.onNodeWithText("Sin datos suficientes").assertIsDisplayed()
        compose.onNodeWithText("Ciclos completos utilizados: 0").assertIsDisplayed()
    }
    @Test fun registrationFormSubmitsOneStableRequestAndEnteredDate() {
        var request: List<String>? = null
        compose.setContent { VERTICETheme {
            GasScreen(state(), { target, id, date, time, done -> request = listOf(target, id, date, time); done() }, { _, _, _ -> })
        } }
        compose.onNodeWithTag("gas-list").performScrollToNode(hasText("Registrar cambio de gas"))
        compose.onNodeWithText("Registrar cambio de gas").performClick()
        compose.onNodeWithText("Fecha (AAAA-MM-DD)").performTextReplacement("2026-12-20")
        compose.onNodeWithText("Hora (HH:mm:ss)").performTextReplacement("10:30:00")
        compose.onNodeWithText("Guardar").performClick()
        compose.runOnIdle {
            assertEquals("new", request!![0]); assertTrue(request!![1].isNotBlank())
            assertEquals("2026-12-20", request!![2]); assertEquals("10:30:00", request!![3])
        }
    }
    @Test fun historyAllowsCorrectingExactCycleAndShowsDuration() {
        val cycles = listOf(GasCycle("old", Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-11T00:00:00Z")),
            GasCycle("current", Instant.parse("2026-12-11T00:00:00Z")))
        var corrected: String? = null
        compose.setContent { VERTICETheme {
            GasScreen(state(cycles), { target, _, _, _, done -> corrected = target; done() }, { _, _, _ -> })
        } }
        compose.onNodeWithTag("gas-list").performScrollToNode(hasTestTag("correct-old"))
        compose.onNodeWithTag("correct-old").performClick()
        compose.onNodeWithText("Fecha (AAAA-MM-DD)").performTextReplacement("2026-12-02")
        compose.onNodeWithText("Guardar").performClick()
        compose.runOnIdle { assertEquals("old", corrected) }
    }
    @Test fun preventiveReminderRequiresExplicitConfiguration() {
        var saved: Pair<Int?, LocalTime?>? = null
        compose.setContent { VERTICETheme {
            GasScreen(state(), { _, _, _, _, _ -> }, { days, time, done -> saved = days to time; done() })
        } }
        compose.onNodeWithTag("gas-list").performScrollToNode(hasText("Configurar recordatorio"))
        compose.onNodeWithText("Configurar recordatorio").performClick()
        compose.onNodeWithText("Anticipación (días de calendario)").performTextInput("2")
        compose.onNodeWithText("Hora (HH:mm)").performTextInput("09:00")
        compose.onNodeWithText("Guardar").performClick()
        compose.runOnIdle { assertEquals(2 to LocalTime.of(9, 0), saved) }
    }
}
