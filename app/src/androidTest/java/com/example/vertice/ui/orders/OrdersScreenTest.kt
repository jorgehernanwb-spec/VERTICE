package com.example.vertice.ui.orders

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.OrderCalendar
import com.example.vertice.ui.theme.VERTICETheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.*

class OrdersScreenTest {
    @get:Rule val compose = createComposeRule()
    private val supplier = Supplier("supplier", "Proveedor prueba", setOf(DayOfWeek.TUESDAY))
    private val now = Instant.parse("2026-11-17T01:30:00Z")
    private val calendar = OrderCalendar(ZoneId.of("America/Santiago"))
    private fun state(data: OrdersSnapshot) = OrdersUiState(data, busy = false,
        catalog = prepareSupplierCatalog(data, now, calendar), zone = calendar.zone.id)

    @Test fun catalogHasOnlyOneCardPerSupplierAndNoFutureLists() {
        val data = OrdersSnapshot(listOf(supplier), (0L..8).map {
            OrderOccurrence("order-$it", supplier.id, LocalDate.of(2026, 11, 17).plusDays(it),
                supplier.name, OrderStatus.PENDING, 0)
        })
        compose.setContent { VERTICETheme { OrdersScreen(state(data), { _, _ -> }, {}, { _, _ -> }, {}, {}, {}, {}) } }
        compose.onNodeWithTag("orders-list").performScrollToNode(hasText(supplier.name))
        compose.onAllNodesWithText(supplier.name).assertCountEquals(1)
        compose.onNodeWithText("Próximos pedidos").assertDoesNotExist()
        compose.onNodeWithText("Pedidos futuros").assertDoesNotExist()
        compose.onNodeWithTag("future-toggle").assertDoesNotExist()
    }

    @Test fun activeOrderOffersBothResponsesWithoutListingOtherOccurrences() {
        var response: OrderStatus? = null
        val order = OrderOccurrence("order", supplier.id, LocalDate.of(2026, 11, 17), supplier.name, OrderStatus.PENDING, 0)
        compose.setContent { VERTICETheme {
            OrdersScreen(state(OrdersSnapshot(listOf(supplier), listOf(order))), { _, _ -> }, {},
                { id, value -> assertEquals("order", id); response = value }, {}, {}, {}, {})
        } }
        compose.onNodeWithTag("orders-list").performScrollToNode(hasText("Pedido realizado"))
        compose.onNodeWithText("Pedido realizado").performClick()
        compose.runOnIdle { assertEquals(OrderStatus.DONE, response) }
        compose.onNodeWithTag("orders-list").performScrollToNode(hasText("No necesito pedir"))
        compose.onNodeWithText("No necesito pedir").performClick()
        compose.runOnIdle { assertEquals(OrderStatus.NOT_NEEDED, response) }
    }

    @Test fun historyRemainsAvailableSeparately() {
        var opened = false
        val history = OrderHistory("responded", "Nombre histórico", LocalDate.of(2026, 11, 10), OrderStatus.DONE, Instant.EPOCH)
        compose.setContent { VERTICETheme {
            OrdersScreen(state(OrdersSnapshot(listOf(supplier), history = listOf(history))),
                  { _, _ -> }, {}, { _, _ -> }, {}, {}, {}, {}, onHistory = { opened = true })
        } }
        compose.onNodeWithText("Historial").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun providerAdministrationStillValidatesAndSavesConfiguredValues() {
        var saved: Supplier? = null
        compose.setContent { VERTICETheme {
            OrdersScreen(OrdersUiState(busy = false), { value, done -> saved = value; done() }, {}, { _, _ -> }, {}, {}, {}, {})
        } }
        compose.onNodeWithText("Administrar").performClick()
        compose.onNodeWithTag("orders-list").performScrollToNode(hasText("Agregar proveedor"))
        compose.onNodeWithText("Agregar proveedor").performClick()
        compose.onNodeWithText("Guardar").performClick()
        compose.onNodeWithText("Ingresa el nombre del proveedor.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Nombre").performScrollTo().performTextInput("Nuevo proveedor")
        compose.onAllNodes(isToggleable())[0].performScrollTo().performClick()
        compose.onNodeWithText("Guardar").performClick()
        compose.runOnIdle {
            assertEquals("Nuevo proveedor", saved?.name)
            assertEquals(setOf(DayOfWeek.MONDAY), saved?.deliveryDays)
            assertEquals(LocalTime.of(22, 0), saved?.notificationTime)
        }
    }
}
