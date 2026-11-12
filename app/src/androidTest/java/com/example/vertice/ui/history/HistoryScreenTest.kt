package com.example.vertice.ui.history

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.filterHistory
import com.example.vertice.ui.theme.VERTICETheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.*

class HistoryScreenTest {
    @get:Rule val compose = createComposeRule()
    @Test fun categoriesAndPeriodFilterExistingEvents() {
        val entries = listOf(
            HistoryEntry("gas:c", RecordCategory.GAS, Instant.parse("2026-12-07T12:00:00Z"), "Cambio de cilindro", "Gas registrado"),
            HistoryEntry("payment:p", RecordCategory.PAYMENTS, Instant.parse("2026-12-06T12:00:00Z"), "Pago confirmado", "Internet · mes 2026-12"),
            HistoryEntry("order:o", RecordCategory.ORDERS, Instant.parse("2026-12-05T12:00:00Z"), "Pedido realizado", "Proveedor histórico"))
        var applied: Pair<String, String>? = null
        compose.setContent {
            var category by remember { mutableStateOf<RecordCategory?>(null) }
            var period by remember { mutableStateOf("" to "") }
            val filtered = filterHistory(entries, category, period.first.takeIf { it.isNotBlank() }?.let(LocalDate::parse),
                period.second.takeIf { it.isNotBlank() }?.let(LocalDate::parse), ZoneOffset.UTC)
            VERTICETheme {
                HistoryScreen(HistoryUiState(filtered, category, period.first, period.second, false),
                    onCategory = { category = it }, onPeriod = { from, through -> applied = from to through; period = from to through },
                    today = LocalDate.of(2026, 12, 7))
            }
        }
        compose.onNode(hasText("Pagos") and hasClickAction()).performClick()
        compose.onNodeWithTag("history-list").performScrollToNode(hasText("Internet · mes 2026-12"))
        compose.onNodeWithText("Internet · mes 2026-12").assertIsDisplayed()
        compose.onNodeWithText("Proveedor histórico").assertDoesNotExist()
        compose.onNodeWithContentDescription("Seleccionar fecha inicial").assertDoesNotExist()
        compose.onNodeWithTag("history-list").performScrollToNode(hasTestTag("history-advanced-toggle"))
        compose.onNodeWithTag("history-advanced-toggle").performClick()
        compose.onNodeWithTag("history-list").performScrollToNode(hasContentDescription("Seleccionar fecha inicial"))
        compose.onNodeWithContentDescription("Seleccionar fecha inicial").performClick()
        compose.onNodeWithText("Confirmar fecha").performClick()
        compose.onNodeWithContentDescription("Seleccionar fecha final").performClick()
        compose.onNodeWithText("Confirmar fecha").performClick()
        compose.onNodeWithText("Aplicar período").performClick()
        compose.onNodeWithTag("history-list").performScrollToNode(hasText("No hay registros para estos filtros."))
        compose.runOnIdle { assertEquals("2026-12-07" to "2026-12-07", applied) }
    }
}
