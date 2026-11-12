package com.example.vertice.ui.orders

import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.OrderCalendar
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class SupplierCatalogTest {
    private val calendar = OrderCalendar(ZoneId.of("America/Santiago"))
    private val supplier = Supplier("s", "Proveedor", setOf(DayOfWeek.TUESDAY))
    private val delivery = LocalDate.of(2026, 11, 17)
    private fun order(id: String = "o", date: LocalDate = delivery) =
        OrderOccurrence(id, supplier.id, date, supplier.name, OrderStatus.PENDING, 0)
    private fun catalog(now: String, orders: List<OrderOccurrence> = listOf(order())) =
        prepareSupplierCatalog(OrdersSnapshot(listOf(supplier), orders), Instant.parse(now), calendar)

    @Test fun oneCardPerActiveSupplierRegardlessOfInternalOccurrenceCount() {
        val cards = prepareSupplierCatalog(OrdersSnapshot(listOf(supplier, supplier.copy(id = "manual"),
            supplier.copy(id = "inactive", active = false)), (0L..8).map { order("$it", delivery.plusDays(it)) }),
            Instant.parse("2026-11-16T15:00:00Z"), calendar)
        assertEquals(listOf("s", "manual"), cards.map { it.supplier.id })
        assertTrue(cards.all { it.activeOrder == null })
    }
    @Test fun startsAtFirstReminderAndDoesNotExposeFutureOrders() {
        assertNull(catalog("2026-11-17T00:59:00Z").single().activeOrder)
        assertEquals("o", catalog("2026-11-17T01:00:00Z").single().activeOrder?.id)
    }
    @Test fun afterMidnightKeepsPreviousOrderOccurrenceUntilWindowEnds() {
        assertEquals("o", catalog("2026-11-17T04:00:00Z").single().activeOrder?.id)
        assertEquals("o", catalog("2026-11-17T05:00:00Z").single().activeOrder?.id)
        assertNull(catalog("2026-11-17T05:01:00Z").single().activeOrder)
    }
    @Test fun answeredOrObsoleteOrdersNeverBecomeActive() {
        val now = "2026-11-17T01:30:00Z"
        assertNull(catalog(now, listOf(order().copy(status = OrderStatus.DONE))).single().activeOrder)
        assertNull(catalog(now, listOf(order().copy(scheduled = false))).single().activeOrder)
        assertNull(catalog(now, listOf(order().copy(revision = 2))).single().activeOrder)
    }
    @Test fun midnightWindowUsesSelectedDeviceZone() {
        val data = OrdersSnapshot(listOf(supplier), listOf(order()))
        val now = Instant.parse("2026-11-17T01:30:00Z")
        assertNotNull(prepareSupplierCatalog(data, now, OrderCalendar(ZoneId.of("UTC"))).single().activeOrder)
        assertNull(prepareSupplierCatalog(data, now, OrderCalendar(ZoneId.of("Asia/Tokyo"))).single().activeOrder)
    }
    @Test fun monkeyDisplayAliasDoesNotChangePersistedNameOrId() {
        val monkey = supplier.copy(id = "initial-monkey", name = "Monkey / IceMonkey")
        val card = prepareSupplierCatalog(OrdersSnapshot(listOf(monkey)), Instant.EPOCH, calendar).single()
        assertEquals("Monkey", card.name)
        assertEquals(monkey, card.supplier)
    }
}
