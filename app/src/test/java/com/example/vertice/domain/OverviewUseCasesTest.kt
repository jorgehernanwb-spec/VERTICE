package com.example.vertice.domain

import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class OverviewUseCasesTest {
    private val now = Instant.parse("2026-12-15T12:00:00Z")
    private val supplier = Supplier("s", "Nombre actual", setOf(DayOfWeek.MONDAY))
    private val service = PaymentService("internet", "Internet", 10, 15)
    private fun data() = AppSnapshot(
        OrdersSnapshot(listOf(supplier), listOf(OrderOccurrence("o", "s", LocalDate.of(2026, 12, 16), "Antiguo", OrderStatus.PENDING, 0)),
            listOf(OrderHistory("done", "Nombre histórico", LocalDate.of(2026, 12, 14), OrderStatus.DONE, now.minusSeconds(30)),
                OrderHistory("skip", "Otro histórico", LocalDate.of(2026, 12, 13), OrderStatus.NOT_NEEDED, now.minusSeconds(50)))),
        PaymentsSnapshot(listOf(service), listOf(PaymentOccurrence("p", "internet", YearMonth.of(2026, 12), "Internet", false)),
            listOf(PaymentHistory("paid", "Internet", YearMonth.of(2026, 11), now.minusSeconds(10)))),
        GasSnapshot(listOf(GasCycle("first", now.minus(Duration.ofDays(20)), now.minus(Duration.ofDays(10))),
            GasCycle("current", now.minus(Duration.ofDays(10))))),
        listOf(ReminderPlan("plan", "o", now.plusSeconds(60), 0, false, "SCHEDULED")), emptyList())

    @Test fun unifiedHistoryIsRecentFirstWithUniqueCrossCategoryKeys() {
        val result = unifiedHistory(data())
        assertEquals(5, result.size)
        assertEquals(5, result.map { it.id }.distinct().size)
        assertEquals("payment:paid", result.first().id)
        assertEquals(result.map { it.occurredAt }.sortedDescending(), result.map { it.occurredAt })
        assertEquals(2, result.count { it.category == RecordCategory.GAS })
    }
    @Test fun snapshotsSurviveRenamedOrDisabledProviderAndDuplicateReferencesDoNotDuplicateEvents() {
        val source = data()
        val changed = source.copy(orders = source.orders.copy(suppliers = listOf(supplier.copy(name = "Nuevo", active = false)),
            history = source.orders.history + source.orders.history))
        val history = unifiedHistory(changed)
        assertEquals(2, history.count { it.category == RecordCategory.ORDERS })
        assertTrue(history.any { it.description.contains("Nombre histórico") })
        assertTrue(history.any { it.title == "No necesito pedir" })
    }
    @Test fun filtersUseInclusiveLocalDateAndCategory() {
        val entries = listOf(HistoryEntry("a", RecordCategory.ORDERS, Instant.parse("2026-12-16T01:00:00Z"), "Pedido", "A"),
            HistoryEntry("b", RecordCategory.GAS, Instant.parse("2026-12-16T02:00:00Z"), "Gas", "B"))
        assertEquals(listOf("a"), filterHistory(entries, RecordCategory.ORDERS, LocalDate.of(2026, 12, 15),
            LocalDate.of(2026, 12, 15), ZoneId.of("America/Santiago")).map { it.id })
        assertTrue(filterHistory(entries, null, LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 15), ZoneOffset.UTC).isEmpty())
    }
    @Test(expected = IllegalArgumentException::class) fun reversedPeriodIsRejected() {
        filterHistory(emptyList(), null, LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 1), ZoneOffset.UTC)
    }
    @Test fun availablePermissionDoesNotInventScheduledAlarms() {
        val source = data().copy(orderPlans = emptyList())
        val status = reminderStatuses(source, DevicePermissions(true, true), now)
        assertEquals(ReminderState.WAITING, status.first { it.id == "order:s" }.state)
        assertEquals(ReminderState.CONFIGURATION, status.first { it.id == "payment:internet" }.state)
    }
    @Test fun deniedPermissionsAndBlockedChannelsOverridePersistedScheduledState() {
        assertEquals(ReminderState.BLOCKED, reminderStatuses(data(), DevicePermissions(false, true), now).first().state)
        assertEquals(ReminderState.BLOCKED, reminderStatuses(data(), DevicePermissions(true, false), now).first().state)
        assertEquals(ReminderState.BLOCKED, reminderStatuses(data(), DevicePermissions(true, true, setOf(RecordCategory.ORDERS)), now).first().state)
        assertEquals(ReminderState.ACTIVE, reminderStatuses(data(), DevicePermissions(true, true), now).first().state)
    }
    @Test fun oldRevisionsResolvedOrdersAndCancelledPlansAreNotActive() {
        val source = data()
        val old = source.copy(orderPlans = source.orderPlans.map { it.copy(revision = 10) })
        assertEquals(ReminderState.WAITING, reminderStatuses(old, DevicePermissions(true, true), now).first().state)
        val resolved = source.copy(orders = source.orders.copy(orders = source.orders.orders.map { it.copy(status = OrderStatus.DONE) }))
        assertEquals(ReminderState.WAITING, reminderStatuses(resolved, DevicePermissions(true, true), now).first().state)
    }
    @Test fun gasWaitsForStatisticsEvenWithConfiguredReminder() {
        val source = data().copy(gas = GasSnapshot(settings = GasSettings(2, LocalTime.NOON)))
        val gas = reminderStatuses(source, DevicePermissions(true, true), now).last()
        assertEquals(ReminderState.WAITING, gas.state)
        assertTrue(gas.explanation.contains("Sin datos suficientes"))
    }
}
