package com.example.vertice.domain.usecase

import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.*

class GasUseCases(private val repository: GasRepository, private val scheduler: GasScheduler,
    private val clock: Clock, private val calendar: OrderCalendar = OrderCalendar()) {
    private val mutex = Mutex()
    suspend fun refresh(): GasOverview = mutex.withLock { refreshInternal() }
    private suspend fun refreshInternal(): GasOverview {
        repository.initialize(); repository.generateReminder(); scheduler.ensureRecovery()
        var diagnostic = scheduler.diagnose()
        for (plan in repository.snapshot().plans) {
            when {
                repository.validPlan(plan.id) == null -> {
                    scheduler.cancel(plan); scheduler.dismiss(plan.cycleId); repository.markPlan(plan.id, "CANCELLED")
                }
                plan.syncState == "DELIVERED" -> scheduler.cancel(plan)
                plan.fireAt <= clock.instant() -> { scheduler.cancel(plan); repository.markPlan(plan.id, "EXPIRED") }
                else -> {
                    val error = scheduler.schedule(plan)
                    if (error != null) diagnostic = error
                    repository.markPlan(plan.id, if (error == null) "SCHEDULED" else "BLOCKED")
                }
            }
        }
        val data = repository.snapshot()
        val statistics = GasRules.statistics(data.cycles, clock.instant())
        val target = GasRules.reminderAt(statistics, data.settings, calendar)
        val current = data.cycles.singleOrNull { it.endedAt == null }
        val currentPlans = data.plans.filter { !it.cancelled && it.cycleId == current?.id && it.revision == data.settings.revision }
        val status = when {
            statistics.nextChange == null -> "Sin datos suficientes para un recordatorio"
            !data.settings.configured -> "Configura anticipación y hora"
            target == null -> "La hora del aviso queda después de la estimación. Ajusta la anticipación."
            currentPlans.any { it.syncState == "DELIVERED" } -> "Recordatorio emitido para el cilindro actual"
            target <= clock.instant() -> "La fecha del aviso ya pasó. Ajusta la configuración si necesitas otro aviso."
            diagnostic != null -> "Recordatorio bloqueado: $diagnostic"
            currentPlans.any { it.syncState == "SCHEDULED" } -> "Recordatorio programado"
            else -> "Recordatorio pendiente de programación"
        }
        return GasOverview(data, statistics, status, diagnostic)
    }
    suspend fun register(requestId: String, installedAt: Instant): GasOverview = mutex.withLock {
        repository.initialize(); repository.register(requestId, installedAt); refreshInternal()
    }
    suspend fun correct(id: String, installedAt: Instant): GasOverview = mutex.withLock {
        repository.initialize(); repository.correct(id, installedAt); refreshInternal()
    }
    suspend fun configure(advanceDays: Int?, time: LocalTime?): GasOverview = mutex.withLock {
        repository.initialize(); repository.configure(advanceDays, time); refreshInternal()
    }
    suspend fun receive(id: String) = mutex.withLock {
        repository.initialize(); repository.generateReminder()
        repository.validPlan(id)?.let { (plan, cycle) ->
            val statistics = GasRules.statistics(repository.snapshot().cycles, clock.instant())
            val estimate = statistics.nextChange
            if (plan.syncState != "DELIVERED" && plan.fireAt <= clock.instant() && estimate != null && clock.instant() <= estimate) {
                repository.markPlan(id, if (scheduler.notify(cycle, estimate)) "DELIVERED" else "BLOCKED")
            }
        }
        refreshInternal()
        Unit
    }
}
