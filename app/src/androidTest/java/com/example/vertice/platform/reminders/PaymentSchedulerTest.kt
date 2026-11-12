package com.example.vertice.platform.reminders

import androidx.test.platform.app.InstrumentationRegistry
import com.example.vertice.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.UUID

class PaymentSchedulerTest {
    @Test fun paymentActionHasIndependentIdentityPerServiceAndPeriod() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scheduler = AndroidPaymentScheduler(context) {}
        val id = UUID.randomUUID().toString()
        val first = PaymentOccurrence("$id:2026-12", "toteat", YearMonth.of(2026, 12), "Toteat", false)
        val notifications = listOf(scheduler.notificationFor(first, 1),
            scheduler.notificationFor(first.copy(id = "$id:2027-01", period = YearMonth.of(2027, 1)), 1),
            scheduler.notificationFor(first.copy(id = "internet:$id", serviceId = "internet"), 1))
        try {
            assertTrue(notifications.all { it.actions.single().title.toString() == "Pagado" })
            assertEquals(3, notifications.map { it.actions.single().actionIntent }.distinct().size)
        } finally { notifications.forEach { it.actions.single().actionIntent.cancel() } }
    }
    @Test fun deniedAccessIsReportedBySchedulingAndDoesNotBecomeSuccess() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scheduler = AndroidPaymentScheduler(context) {}
        val plan = PaymentPlan("test-${UUID.randomUUID()}", "test", Instant.now().plusSeconds(86400), 0)
        try { assertEquals(scheduler.diagnose(), scheduler.schedule(plan)) }
        finally { scheduler.cancel(plan) }
    }
}
