package com.example.vertice.domain

import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.*
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class GasUseCasesTest {
    private val calendar = OrderCalendar(ZoneOffset.UTC)
    private val clock = Clock.fixed(Instant.parse("2026-01-12T12:00:00Z"), ZoneOffset.UTC)
    private val repository = FakeRepository()
    private val scheduler = FakeScheduler()
    private val cases = GasUseCases(repository, scheduler, clock, calendar)
    @Test fun blockedPermissionNeverReportsProgrammedSuccess() = runBlocking {
        scheduler.blocked = true
        val result = cases.refresh()
        assertNotNull(result.diagnostic)
        assertTrue(result.reminderStatus.contains("bloqueado"))
        assertEquals("BLOCKED", repository.plan.syncState)
    }
    @Test fun invalidatedOldCyclePlanIsCancelledWithoutNotification() = runBlocking {
        repository.plan = repository.plan.copy(cancelled = true)
        cases.receive("plan")
        assertTrue(scheduler.cancelled)
        assertEquals(0, scheduler.notifications)
    }
    @Test fun dueReminderDeliversOnceWithoutAViewModel() = runBlocking {
        val due = Clock.fixed(Instant.parse("2026-01-19T10:00:00Z"), ZoneOffset.UTC)
        val cases = GasUseCases(repository, scheduler, due, calendar)
        cases.receive("plan"); cases.receive("plan")
        assertEquals(1, scheduler.notifications)
        assertEquals("DELIVERED", repository.plan.syncState)
    }
    @Test fun reminderAfterEstimatedChangeIsNotReplayed() = runBlocking {
        GasUseCases(repository, scheduler,
            Clock.fixed(Instant.parse("2026-01-25T00:00:00Z"), ZoneOffset.UTC), calendar).receive("plan")
        assertEquals(0, scheduler.notifications)
    }
    private class FakeRepository : GasRepository {
        private val cycles = listOf(GasCycle("old", Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-11T00:00:00Z")),
            GasCycle("active", Instant.parse("2026-01-11T00:00:00Z")))
        var plan = GasPlan("plan", "active", Instant.parse("2026-01-19T09:00:00Z"), 0)
        override suspend fun initialize() {}
        override suspend fun snapshot() = GasSnapshot(cycles, GasSettings(2, LocalTime.of(9, 0)), listOf(plan))
        override suspend fun register(requestId: String, installedAt: Instant) {}
        override suspend fun correct(id: String, installedAt: Instant) {}
        override suspend fun configure(advanceDays: Int?, time: LocalTime?) {}
        override suspend fun generateReminder() {}
        override suspend fun validPlan(id: String): Pair<GasPlan, GasCycle>? = if (id == plan.id && !plan.cancelled) plan to cycles.last() else null
        override suspend fun markPlan(id: String, state: String) { plan = plan.copy(syncState = state) }
    }
    private class FakeScheduler : GasScheduler {
        var blocked = false
        var cancelled = false
        var notifications = 0
        override fun diagnose(): String? = if (blocked) "Bloqueado" else null
        override fun schedule(plan: GasPlan): String? = diagnose()
        override fun cancel(plan: GasPlan) { cancelled = true }
        override fun dismiss(sourceId: String) {}
        override fun notify(cycle: GasCycle, estimatedChange: Instant): Boolean { notifications++; return !blocked }
    }
}
