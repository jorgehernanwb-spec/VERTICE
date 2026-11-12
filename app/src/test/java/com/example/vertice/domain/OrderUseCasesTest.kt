package com.example.vertice.domain

import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.*
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class OrderUseCasesTest {
    @Test fun notificationResponsesWorkWithoutAnyViewModelAndCancelRemainingAlarms() = runBlocking {
        for (response in listOf(OrderStatus.DONE, OrderStatus.NOT_NEEDED)) {
            repository.status = OrderStatus.PENDING
            cases.respondFromReminder("order", 0, response)
            assertEquals(response, repository.status)
            assertTrue(scheduler.cancelled.contains("plan"))
        }
    }
    @Test fun staleOrUnknownNotificationCannotResolveAnOrder() = runBlocking {
        cases.respondFromReminder("order", 999, OrderStatus.DONE)
        cases.respondFromReminder("unknown", 0, OrderStatus.DONE)
        assertEquals(OrderStatus.PENDING, repository.status)
        assertEquals(0, repository.historyCount)
    }
    @Test fun repeatedNotificationActionKeepsOneHistoryResponse() = runBlocking {
        cases.respondFromReminder("order", 0, OrderStatus.DONE)
        cases.respondFromReminder("order", 0, OrderStatus.NOT_NEEDED)
        assertEquals(1, repository.historyCount)
        assertEquals(OrderStatus.DONE, repository.status)
    }
    @Test fun clockRollbackDoesNotScheduleAnAlreadyDeliveredReminderAgain() = runBlocking {
        repository.planState = "DELIVERED"
        cases.refresh()
        assertEquals("DELIVERED", repository.planState)
    }
    private val clock = Clock.fixed(Instant.parse("2026-11-17T01:30:00Z"), ZoneId.of("America/Santiago"))
    private val repository = FakeRepository()
    private val scheduler = FakeScheduler()
    private val reconciler = ReminderReconciler(repository, scheduler, clock, OrderCalendar(clock.zone))
    private val cases = OrderUseCases(repository, reconciler)

    @Test fun bothResponsesCancelAndDoNotResolveFutureOccurrence() = runBlocking {
        for (response in listOf(OrderStatus.DONE, OrderStatus.NOT_NEEDED)) {
            repository.status = OrderStatus.PENDING
            cases.resolve("order", response)
            assertEquals(response, repository.status)
            assertTrue(scheduler.cancelled.contains("plan"))
            assertEquals(OrderStatus.PENDING, repository.futureStatus)
        }
    }
    @Test fun repeatedResponseDoesNotDuplicateHistory() = runBlocking {
        cases.resolve("order", OrderStatus.DONE)
        cases.resolve("order", OrderStatus.NOT_NEEDED)
        assertEquals(1, repository.historyCount)
        assertEquals(OrderStatus.DONE, repository.status)
    }
    @Test fun blockedPermissionIsNotReportedAsScheduled() = runBlocking {
        scheduler.blocked = true
        assertNotNull(cases.refresh().second)
        assertEquals("BLOCKED", repository.planState)
    }
    @Test fun expiredPlansDoNotReemitNotificationsOrResolveOrder() = runBlocking {
        repository.fireAt = clock.instant().minusSeconds(60)
        cases.refresh()
        assertEquals("EXPIRED", repository.planState)
        assertEquals(0, scheduler.notifications)
        assertEquals(OrderStatus.PENDING, repository.status)
    }
    @Test fun staleResolvedAlarmIsDiscarded() = runBlocking {
        cases.resolve("order", OrderStatus.DONE)
        cases.receive("plan")
        assertEquals(0, scheduler.notifications)
    }

    @Test fun dueAlarmNotifiesOnlyOnce() = runBlocking {
        repository.fireAt = clock.instant().minusSeconds(30)
        reconciler.receive("plan")
        reconciler.receive("plan")
        assertEquals(1, scheduler.notifications)
        assertEquals("DELIVERED", repository.planState)
    }

    @Test fun lateAlarmOutsideWindowIsDiscardedWithoutChangingOrder() = runBlocking {
        val lateClock = Clock.fixed(Instant.parse("2026-11-17T08:00:00Z"), clock.zone)
        ReminderReconciler(repository, scheduler, lateClock, OrderCalendar(clock.zone)).receive("plan")
        assertEquals(0, scheduler.notifications)
        assertEquals("EXPIRED", repository.planState)
        assertEquals(OrderStatus.PENDING, repository.status)
    }

    private class FakeScheduler : ReminderScheduler {
        var blocked = false
        val cancelled = mutableListOf<String>()
        var notifications = 0
        override fun diagnose(): String? = if (blocked) "Bloqueado" else null
        override fun schedule(plan: ReminderPlan): String? = diagnose()
        override fun cancel(plan: ReminderPlan) { cancelled += plan.id }
        override fun dismiss(sourceId: String) {}
        override fun notify(order: OrderOccurrence): Boolean { notifications++; return true }
    }

    private class FakeRepository : OrderRepository {
        var status = OrderStatus.PENDING
        val futureStatus = OrderStatus.PENDING
        var historyCount = 0
        var planState = "PENDING"
        var fireAt = Instant.parse("2026-11-17T02:00:00Z")
        private fun order() = OrderOccurrence("order", "supplier", LocalDate.of(2026, 11, 17), "Nombre", status, 0)
        private fun plan() = ReminderPlan("plan", "order", fireAt, 0, status != OrderStatus.PENDING, planState)
        override suspend fun initialize() {}
        override suspend fun snapshot() = OrdersSnapshot(
            suppliers = listOf(Supplier("supplier", "Nombre", setOf(DayOfWeek.TUESDAY))), orders = listOf(order()))
        override suspend fun saveSupplier(supplier: Supplier) {}
        override suspend fun deactivateSupplier(id: String) {}
        override suspend fun generateOccurrences() {}
        override suspend fun resolveAndQueueCancellation(id: String, response: OrderStatus): Boolean {
            require(response != OrderStatus.PENDING)
            if (status != OrderStatus.PENDING) return false
            status = response; historyCount++; return true
        }
        override suspend fun plans() = listOf(plan())
        override suspend fun validPlan(id: String): Pair<ReminderPlan, OrderOccurrence>? =
            if (status == OrderStatus.PENDING) plan() to order() else null
        override suspend fun markPlan(id: String, state: String) { planState = state }
    }
}
