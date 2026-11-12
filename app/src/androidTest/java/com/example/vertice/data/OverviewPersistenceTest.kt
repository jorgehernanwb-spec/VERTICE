package com.example.vertice.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vertice.data.local.OrdersDatabase
import com.example.vertice.data.repository.*
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.PermissionStatus
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.UUID

class OverviewPersistenceTest {
    @Test fun unifiedConsultationPreservesSnapshotsAndAllExistingRecords() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "overview-test-${UUID.randomUUID()}.db"
        val db = Room.databaseBuilder(context, OrdersDatabase::class.java, name).build()
        val clock = Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC)
        val calendar = OrderCalendar(ZoneOffset.UTC)
        try {
            val orders = RoomOrderRepository(db, clock, calendar)
            val payments = RoomPaymentRepository(db, clock, PaymentCalendar(calendar))
            val gas = RoomGasRepository(db, clock, calendar)
            orders.initialize(); orders.generateOccurrences()
            val first = orders.snapshot().orders.take(2)
            orders.resolveAndQueueCancellation(first[0].id, OrderStatus.DONE)
            orders.resolveAndQueueCancellation(first[1].id, OrderStatus.NOT_NEEDED)
            val supplier = orders.snapshot().suppliers.first { it.id == first[0].supplierId }
            orders.saveSupplier(supplier.copy(name = "Nombre editado")); orders.deactivateSupplier(supplier.id)
            payments.initialize(); payments.generate(); payments.markPaidAndQueueCancellation("toteat:2026-12")
            gas.initialize()
            gas.register("first", Instant.parse("2026-12-01T00:00:00Z"))
            gas.register("second", Instant.parse("2026-12-11T00:00:00Z"))
            gas.register("third", Instant.parse("2026-12-21T00:00:00Z"))
            val repository = RoomOverviewRepository(db, orders, payments, gas)
            val before = repository.read()
            val history = LoadHistoryUseCase(repository)
            val entries = history.execute()
            assertEquals(6, entries.size)
            assertEquals(6, entries.map { it.id }.distinct().size)
            assertTrue(entries.any { it.description.contains(first[0].nameSnapshot) })
            assertFalse(entries.any { it.description.contains("Nombre editado") })
            assertEquals(entries, history.execute())
            val settings = LoadSettingsUseCase(repository, object : PermissionStatus {
                override fun read() = DevicePermissions(false, false)
            }, clock).execute()
            assertFalse(settings.permissions.notificationsAllowed)
            assertEquals(before, repository.read())
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
