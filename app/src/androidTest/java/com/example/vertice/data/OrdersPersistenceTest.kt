package com.example.vertice.data

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vertice.data.local.OrdersDatabase
import com.example.vertice.data.repository.RoomOrderRepository
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.ReminderScheduler
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.time.*
import java.util.UUID

class OrdersPersistenceTest {
    @Test fun zoneChangesReplanWithoutRemovingOccurrencesOrHistory() = runBlocking {
        var zone = ZoneId.of("America/Santiago")
        val calendar = OrderCalendar { zone }
        val repository = RoomOrderRepository(db, clock, calendar)
        repository.initialize(); repository.generateOccurrences()
        val before = repository.snapshot()
        val resolved = before.orders.first()
        repository.resolveAndQueueCancellation(resolved.id, OrderStatus.DONE)
        val history = repository.snapshot().history
        val oldPlan = repository.plans().first { !it.cancelled }
        zone = ZoneId.of("Asia/Tokyo")
        repository.generateOccurrences()
        val after = repository.snapshot()
        assertTrue(after.orders.map { it.id }.containsAll(before.orders.map { it.id }))
        assertEquals(history, after.history)
        assertEquals(4, after.suppliers.size)
        assertEquals(after.orders.size, after.orders.map { it.supplierId to it.deliveryDate }.distinct().size)
        assertNull(repository.validPlan(oldPlan.id))
        val fullWindowOrder = after.orders.first { it.deliveryDate == LocalDate.of(2026, 11, 20) }
        val validPlans = repository.plans().filter { it.orderId == fullWindowOrder.id && repository.validPlan(it.id) != null }
        assertEquals(listOf(22, 23, 0, 1, 2), validPlans.sortedBy { it.fireAt }.map { it.fireAt.atZone(zone).hour })
        zone = ZoneId.of("America/Santiago")
        repository.generateOccurrences()
        assertEquals(history, repository.snapshot().history)
        assertNull(repository.validPlan(oldPlan.id))
    }

    @Test fun persistedPlansAreRestoredAfterReopeningWithoutScreenOrDuplicates() = runBlocking {
        val calendar = OrderCalendar(ZoneId.of("America/Santiago"))
        val firstRepository = RoomOrderRepository(db, clock, calendar)
        val firstScheduler = RecordingScheduler()
        OrderUseCases(firstRepository, ReminderReconciler(firstRepository, firstScheduler, clock, calendar)).refresh()
        val expectedIds = firstScheduler.scheduled.toSet()
        assertFalse(expectedIds.isEmpty())
        db.close(); open()
        val reopenedRepository = RoomOrderRepository(db, clock, calendar)
        val afterReboot = RecordingScheduler()
        val cases = OrderUseCases(reopenedRepository, ReminderReconciler(reopenedRepository, afterReboot, clock, calendar))
        cases.refresh(); cases.refresh()
        assertEquals(expectedIds, afterReboot.scheduled.toSet())
        val orders = reopenedRepository.snapshot().orders
        assertEquals(orders.size, orders.map { it.id }.distinct().size)
        assertTrue(afterReboot.recoveryRequested)
    }

    private class RecordingScheduler : ReminderScheduler {
        val scheduled = mutableSetOf<String>()
        var recoveryRequested = false
        override fun ensureRecovery() { recoveryRequested = true }
        override fun diagnose(): String? = null
        override fun schedule(plan: ReminderPlan): String? { scheduled += plan.id; return null }
        override fun cancel(plan: ReminderPlan) { scheduled -= plan.id }
        override fun dismiss(sourceId: String) {}
        override fun notify(order: OrderOccurrence) = true
    }
    private lateinit var context: Context
    private lateinit var db: OrdersDatabase
    private lateinit var repository: RoomOrderRepository
    private lateinit var databaseName: String
    private val clock = Clock.fixed(Instant.parse("2026-11-16T15:00:00Z"), ZoneId.of("America/Santiago"))

    @Before fun setup() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        databaseName = "orders-test-${UUID.randomUUID()}.db"
        open()
    }
    private fun open() {
        db = Room.databaseBuilder(context, OrdersDatabase::class.java, databaseName).build()
        repository = RoomOrderRepository(db, clock)
    }
    @After fun cleanup() { db.close(); context.deleteDatabase(databaseName) }

    @Test fun seedAndOccurrencesAreUniqueAcrossReopen() = runBlocking {
        repository.initialize(); repository.generateOccurrences()
        val initial = repository.snapshot()
        db.close(); open()
        repository.initialize(); repository.generateOccurrences()
        val reopened = repository.snapshot()
        assertEquals(4, reopened.suppliers.size)
        assertEquals(initial.orders.size, reopened.orders.size)
        assertEquals(reopened.orders.size, reopened.orders.map { it.supplierId to it.deliveryDate }.distinct().size)
    }

    @Test fun concurrentResponsesAreAtomicAndPersistHistoryOnce() = runBlocking {
        repository.initialize(); repository.generateOccurrences()
        val initial = repository.snapshot()
        val order = initial.orders.first()
        coroutineScope {
            launch { repository.resolveAndQueueCancellation(order.id, OrderStatus.DONE) }
            launch { repository.resolveAndQueueCancellation(order.id, OrderStatus.NOT_NEEDED) }
        }
        db.close(); open()
        val result = repository.snapshot()
        assertEquals(1, result.history.size)
        assertTrue(result.orders.first { it.id == order.id }.status != OrderStatus.PENDING)
        assertEquals(result.history.single().result, result.orders.first { it.id == order.id }.status)
        assertTrue(result.orders.filter { it.id != order.id }.all { it.status == OrderStatus.PENDING })
        assertTrue(repository.plans().filter { it.orderId == order.id }.all { it.cancelled })
    }

    @Test fun deactivationPreservesHistoryAndDoesNotReseedSupplier() = runBlocking {
        repository.initialize(); repository.generateOccurrences()
        val order = repository.snapshot().orders.first()
        repository.resolveAndQueueCancellation(order.id, OrderStatus.DONE)
        repository.deactivateSupplier(order.supplierId)
        repository.initialize()
        assertFalse(repository.snapshot().suppliers.first { it.id == order.supplierId }.active)
        assertEquals(1, repository.snapshot().history.size)
        assertEquals(4, repository.snapshot().suppliers.size)
        assertTrue(repository.plans().filter { it.orderId == order.id }.all { it.cancelled })
    }

    @Test fun editingInvalidatesOldPlansAndKeepsSnapshots() = runBlocking {
        repository.initialize(); repository.generateOccurrences()
        val before = repository.snapshot()
        val supplier = before.suppliers.first()
        val order = before.orders.first { it.supplierId == supplier.id }
        repository.resolveAndQueueCancellation(order.id, OrderStatus.DONE)
        val oldPlan = repository.plans().first { it.orderId != order.id && it.orderId.startsWith(supplier.id) }
        repository.saveSupplier(supplier.copy(name = "Nuevo nombre", notificationTime = LocalTime.of(21, 0)))
        repository.generateOccurrences()
        assertNull(repository.validPlan(oldPlan.id))
        assertEquals(supplier.name, repository.snapshot().history.single().name)
        assertEquals(OrderStatus.DONE, repository.snapshot().orders.first { it.id == order.id }.status)
    }

    @Test fun customSupplierAndCalendarSurviveReopen() = runBlocking {
        repository.initialize()
        val supplier = Supplier("custom", "Proveedor prueba", setOf(DayOfWeek.MONDAY), LocalTime.of(20, 0))
        repository.saveSupplier(supplier)
        db.close(); open()
        assertEquals(supplier, repository.snapshot().suppliers.first { it.id == "custom" })
    }
}
