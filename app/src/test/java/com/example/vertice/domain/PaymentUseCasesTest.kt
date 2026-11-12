package com.example.vertice.domain

import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.*
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PaymentUseCasesTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-05T12:00:00Z"), ZoneOffset.UTC)
    private val calendar = PaymentCalendar(OrderCalendar(ZoneOffset.UTC))
    private val repository = FakeRepository()
    private val scheduler = FakeScheduler()
    private val cases = PaymentUseCases(repository, scheduler, clock, calendar)
    @Test fun deniedPermissionDoesNotClaimSuccessfulScheduling() = runBlocking {
        scheduler.blocked = true
        assertNotNull(cases.refresh().second)
        assertEquals("BLOCKED", repository.state)
    }
    @Test fun paymentCancelsRemainingAlarmsAndHistoryIsIdempotent() = runBlocking {
        cases.markCurrentPaid("now"); cases.markCurrentPaid("now")
        assertTrue(repository.paid)
        assertEquals(1, repository.historyCount)
        assertTrue(scheduler.cancelled)
    }
    @Test fun notificationChecksIdentityAndRevision() = runBlocking {
        cases.respondFromNotification("unknown", 0)
        cases.respondFromNotification("now", 9)
        assertFalse(repository.paid)
        cases.respondFromNotification("now", 0)
        assertTrue(repository.paid)
        assertEquals(1, repository.historyCount)
    }
    @Test fun futureMonthCannotBeConfirmedFromNotificationOrUi() = runBlocking {
        repository.period = YearMonth.of(2027, 1)
        cases.respondFromNotification("now", 0)
        assertFalse(repository.paid)
        try { cases.markCurrentPaid("now"); fail("Future period was accepted") }
        catch (_: IllegalArgumentException) { }
    }
    @Test fun alreadyPaidOccurrenceNeverNotifies() = runBlocking {
        cases.markCurrentPaid("now"); cases.receive("plan")
        assertEquals(0, scheduler.notifications)
    }
    @Test fun dueAlarmWorksWithoutAnyScreenAndOnlyDeliversOnce() = runBlocking {
        repository.fireAt = clock.instant().minusSeconds(1)
        cases.receive("plan"); cases.receive("plan")
        assertEquals(1, scheduler.notifications)
    }
    private class FakeScheduler : PaymentScheduler {
        var blocked = false
        var cancelled = false
        var notifications = 0
        override fun diagnose(): String? = if (blocked) "Bloqueado" else null
        override fun schedule(plan: PaymentPlan): String? = diagnose()
        override fun cancel(plan: PaymentPlan) { cancelled = true }
        override fun dismiss(sourceId: String) {}
        override fun notify(payment: PaymentOccurrence, revision: Int): Boolean { notifications++; return !blocked }
    }
    private class FakeRepository : PaymentRepository {
        var paid = false
        var period = YearMonth.of(2026, 12)
        var fireAt = Instant.parse("2026-12-05T13:00:00Z")
        var state = "PENDING"
        var historyCount = 0
        private fun payment() = PaymentOccurrence("now", "toteat", period, "Toteat", paid)
        private fun plan() = PaymentPlan("plan", "now", fireAt, 0, paid, state)
        override suspend fun initialize() {}
        override suspend fun generate() {}
        override suspend fun snapshot() = PaymentsSnapshot(listOf(PaymentService("toteat", "Toteat", 5, 10, LocalTime.NOON, 1)), listOf(payment()))
        override suspend fun configure(id: String, time: LocalTime?, frequencyDays: Int?) {}
        override suspend fun markPaidAndQueueCancellation(id: String): Boolean {
            if (paid) return false
            paid = true; historyCount++; return true
        }
        override suspend fun plans() = listOf(plan())
        override suspend fun validPlan(id: String): Pair<PaymentPlan, PaymentOccurrence>? = if (!paid) plan() to payment() else null
        override suspend fun markPlan(id: String, state: String) { this.state = state }
    }
}
