package com.example.vertice.data

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vertice.data.local.*
import com.example.vertice.data.repository.RoomPaymentRepository
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.PaymentScheduler
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.time.*
import java.util.UUID

class PaymentsPersistenceTest {
    private lateinit var context: Context
    private lateinit var db: OrdersDatabase
    private lateinit var repository: RoomPaymentRepository
    private lateinit var name: String
    private val zone = ZoneId.of("America/Santiago")
    private val clock = Clock.fixed(Instant.parse("2026-12-05T09:00:00Z"), zone)
    private val calendar = PaymentCalendar(OrderCalendar(zone))
    @Before fun setup() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        name = "payment-test-${UUID.randomUUID()}.db"
        open()
    }
    private fun open() {
        db = Room.databaseBuilder(context, OrdersDatabase::class.java, name).addMigrations(MIGRATION_1_2).build()
        repository = RoomPaymentRepository(db, clock, calendar)
    }
    @After fun cleanup() { db.close(); context.deleteDatabase(name) }

    @Test fun servicesAndMonthlyOccurrencesAreIdempotentAndConfigurationIsInitiallyEmpty() = runBlocking {
        repeat(2) { repository.initialize(); repository.generate() }
        val data = repository.snapshot()
        assertEquals(2, data.services.size)
        assertEquals(4, data.occurrences.size)
        assertEquals(setOf(YearMonth.of(2026, 12), YearMonth.of(2027, 1)), data.occurrences.map { it.period }.toSet())
        assertTrue(data.services.all { !it.configured })
        assertTrue(repository.plans().isEmpty())
    }
    @Test fun configurationPersistsAndOnlyGeneratesInsideWindow() = runBlocking {
        repository.initialize(); repository.configure("toteat", LocalTime.of(10, 0), 2); repository.generate()
        db.close(); open()
        repository.initialize(); repository.generate()
        assertEquals(2, repository.snapshot().services.size)
        val plans = repository.plans()
        assertEquals(6, plans.size)
        assertTrue(plans.all { it.fireAt.atZone(zone).dayOfMonth in listOf(5, 7, 9) })
        assertEquals(LocalTime.of(10, 0), repository.snapshot().services.first { it.id == "toteat" }.time)
    }
    @Test fun repeatedPaymentPreservesOtherServiceAndFutureMonthAndOneHistory() = runBlocking {
        repository.initialize()
        repository.configure("toteat", LocalTime.of(10, 0), 1)
        repository.configure("internet", LocalTime.of(11, 0), 1)
        repository.generate()
        coroutineScope {
            launch { repository.markPaidAndQueueCancellation("toteat:2026-12") }
            launch { repository.markPaidAndQueueCancellation("toteat:2026-12") }
        }
        db.close(); open()
        val data = repository.snapshot()
        assertEquals(listOf("toteat:2026-12"), data.occurrences.filter { it.paid }.map { it.id })
        assertEquals(1, data.history.size)
        assertTrue(repository.plans().filter { it.paymentId == "toteat:2026-12" }.all { it.cancelled })
        assertTrue(repository.plans().filter { it.paymentId != "toteat:2026-12" }.none { it.cancelled })
    }
    @Test fun futurePeriodCannotBeMarkedPaidEvenDirectlyThroughRepository() = runBlocking {
        repository.initialize(); repository.generate()
        try { repository.markPaidAndQueueCancellation("toteat:2027-01"); fail("Future payment accepted") }
        catch (_: IllegalArgumentException) { }
        assertTrue(repository.snapshot().history.isEmpty())
    }
    @Test fun notificationActionOnlyResolvesItsOccurrenceAndRejectsOldRevision() = runBlocking {
        repository.initialize(); repository.configure("toteat", LocalTime.NOON, 1); repository.generate()
        val revision = repository.snapshot().services.first { it.id == "toteat" }.revision
        val cases = PaymentUseCases(repository, FakeScheduler(), clock, calendar)
        cases.respondFromNotification("toteat:2026-12", revision - 1)
        assertTrue(repository.snapshot().history.isEmpty())
        cases.respondFromNotification("toteat:2026-12", revision)
        cases.respondFromNotification("toteat:2026-12", revision)
        val data = repository.snapshot()
        assertEquals(listOf("toteat:2026-12"), data.occurrences.filter { it.paid }.map { it.id })
        assertEquals(1, data.history.size)
    }
    @Test fun configuringAgainCancelsOldPlansAndDoesNotChangePaidHistory() = runBlocking {
        repository.initialize(); repository.configure("toteat", LocalTime.NOON, 1); repository.generate()
        val oldPlan = repository.plans().first()
        repository.markPaidAndQueueCancellation("toteat:2026-12")
        repository.configure("toteat", LocalTime.of(9, 0), 3); repository.generate()
        assertNull(repository.validPlan(oldPlan.id))
        assertEquals(1, repository.snapshot().history.size)
        assertTrue(repository.snapshot().occurrences.first { it.id == "toteat:2026-12" }.paid)
    }
    @Test fun newYearCreatesPendingMonthWithoutInheritingPreviousPayment() = runBlocking {
        repository.initialize(); repository.generate()
        repository.markPaidAndQueueCancellation("toteat:2026-12")
        val january = RoomPaymentRepository(db,
            Clock.fixed(Instant.parse("2027-01-05T12:00:00Z"), zone), calendar)
        january.initialize(); january.generate()
        val data = january.snapshot()
        assertTrue(data.occurrences.first { it.id == "toteat:2026-12" }.paid)
        assertFalse(data.occurrences.first { it.id == "toteat:2027-01" }.paid)
        assertEquals(1, data.history.size)
        assertEquals(2, data.services.size)
    }
    private class FakeScheduler : PaymentScheduler {
        override fun diagnose(): String? = null
        override fun schedule(plan: PaymentPlan): String? = null
        override fun cancel(plan: PaymentPlan) {}
        override fun dismiss(sourceId: String) {}
        override fun notify(payment: PaymentOccurrence, revision: Int) = true
    }
}
