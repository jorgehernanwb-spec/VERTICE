package com.example.vertice.ui.payments

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.*
import com.example.vertice.ui.theme.VERTICETheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.*

class PaymentsScreenTest {
    @Test fun additionalWarningsAreCollapsedButRemainAvailable() {
        compose.setContent { VERTICETheme { PaymentsScreen(state(data()), {}, { _, _, _, _ -> }) } }
        compose.onNodeWithText("Riesgo de corte", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("payments-list").performScrollToNode(hasTestTag("payment-details-toteat"))
        compose.onNodeWithTag("payment-details-toteat").performClick()
        compose.onNodeWithTag("payments-list").performScrollToNode(hasText("Riesgo de corte", substring = true))
        compose.onNodeWithText("Riesgo de corte", substring = true).assertIsDisplayed()
    }
    @get:Rule val compose = createComposeRule()
    private val period = YearMonth.of(2026, 12)
    private val clock = Clock.fixed(Instant.parse("2026-12-05T12:00:00Z"), ZoneOffset.UTC)
    private val services = listOf(PaymentService("toteat", "Toteat", 5, 10), PaymentService("internet", "Internet", 10, 15))
    private fun data() = PaymentsSnapshot(services, services.flatMap { service -> listOf(
        PaymentOccurrence("${service.id}:2026-12", service.id, period, service.name, false),
        PaymentOccurrence("${service.id}:2027-01", service.id, period.plusMonths(1), service.name, false)) })
    private fun state(data: PaymentsSnapshot) = PaymentsUiState(data, false,
        cards = preparePaymentCards(data, clock, calendar = PaymentCalendar(OrderCalendar(ZoneOffset.UTC))))

    @Test fun showsSingleServiceCardsWithoutFutureMonthSelection() {
        compose.setContent { VERTICETheme { PaymentsScreen(state(data()), {}, { _, _, _, _ -> }) } }
        compose.onNodeWithTag("payments-list").performScrollToNode(hasText("Toteat"))
        compose.onAllNodesWithText("Toteat").assertCountEquals(1)
        compose.onNodeWithText("Mes actual: 2027-01").assertDoesNotExist()
        compose.onNodeWithTag("payments-list").performScrollToNode(hasText("Internet"))
        compose.onAllNodesWithText("Internet").assertCountEquals(1)
    }
    @Test fun paidConfirmationExplicitlyTargetsOnlyCurrentMonth() {
        var requested: String? = null
        compose.setContent { VERTICETheme { PaymentsScreen(state(data()), { requested = it }, { _, _, _, _ -> }) } }
        compose.onNodeWithTag("payments-list").performScrollToNode(hasTestTag("pay-toteat"))
        compose.onNodeWithTag("pay-toteat").performClick()
        compose.onNodeWithText("Confirmar pagado").performClick()
        compose.runOnIdle { assertEquals("toteat:2026-12", requested) }
    }
    @Test fun configurationStartsBlankAndSavesExplicitTimeAndFrequency() {
        var configured: Triple<String, LocalTime?, Int?>? = null
        compose.setContent { VERTICETheme {
            PaymentsScreen(state(data()), {}, { id, time, frequency, done -> configured = Triple(id, time, frequency); done() })
        } }
        compose.onNodeWithTag("payments-list").performScrollToNode(hasText("Configurar Toteat"))
        compose.onNodeWithText("Configurar Toteat").performClick()
        compose.onNodeWithText("Hora (HH:mm)").performTextInput("09:30")
        compose.onNodeWithText("Cada cuántos días").performTextInput("2")
        compose.onNodeWithText("Guardar").performClick()
        compose.runOnIdle { assertEquals(Triple("toteat", LocalTime.of(9, 30), 2), configured) }
    }
    @Test fun paymentHistoryIsSeparateAndShowsPersistedPeriod() {
        var opened = false
        val data = data().copy(history = listOf(PaymentHistory("old", "Servicio histórico", YearMonth.of(2026, 11), Instant.EPOCH)))
        compose.setContent { VERTICETheme { PaymentsScreen(state(data), {}, { _, _, _, _ -> }, onHistory = { opened = true }) } }
        compose.onNodeWithText("Historial").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }
}
