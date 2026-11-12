package com.example.vertice.domain.usecase

import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.*

class PaymentUseCases(private val repository: PaymentRepository, private val scheduler: PaymentScheduler,
    private val clock: Clock, private val calendar: PaymentCalendar = PaymentCalendar()) {
    private val mutex = Mutex()
    suspend fun refresh(): Pair<PaymentsSnapshot, String?> = mutex.withLock { refreshInternal() }
    private suspend fun refreshInternal(): Pair<PaymentsSnapshot, String?> {
        repository.initialize()
        repository.generate()
        scheduler.ensureRecovery()
        var diagnostic = scheduler.diagnose()
        for (plan in repository.plans()) {
            when {
                repository.validPlan(plan.id) == null -> {
                    scheduler.cancel(plan); scheduler.dismiss(plan.paymentId)
                    repository.markPlan(plan.id, "CANCELLED")
                }
                plan.syncState == "DELIVERED" -> scheduler.cancel(plan)
                !plan.fireAt.isAfter(clock.instant()) -> {
                    scheduler.cancel(plan); repository.markPlan(plan.id, "EXPIRED")
                }
                else -> {
                    val error = scheduler.schedule(plan)
                    if (error != null) diagnostic = error
                    repository.markPlan(plan.id, if (error == null) "SCHEDULED" else "BLOCKED")
                }
            }
        }
        return repository.snapshot() to diagnostic
    }
    suspend fun configure(id: String, time: LocalTime?, frequencyDays: Int?): Pair<PaymentsSnapshot, String?> = mutex.withLock {
        repository.configure(id, time, frequencyDays)
        refreshInternal()
    }
    suspend fun markCurrentPaid(id: String): Pair<PaymentsSnapshot, String?> = mutex.withLock {
        val payment = requireNotNull(repository.snapshot().occurrences.find { it.id == id }) { "Pago no encontrado." }
        require(payment.period == calendar.currentPeriod(clock)) { "El mes cambió. Actualiza antes de confirmar el pago." }
        repository.markPaidAndQueueCancellation(id)
        refreshInternal()
    }
    suspend fun respondFromNotification(id: String, revision: Int) = mutex.withLock {
        repository.initialize(); repository.generate()
        val data = repository.snapshot()
        val payment = data.occurrences.find { it.id == id && !it.paid && it.period <= calendar.currentPeriod(clock) }
        if (payment != null && data.services.any { it.id == payment.serviceId && it.revision == revision && it.configured }) {
            repository.markPaidAndQueueCancellation(id)
        }
        refreshInternal()
        Unit
    }
    suspend fun receive(id: String) = mutex.withLock {
        repository.initialize(); repository.generate()
        val valid = repository.validPlan(id)
        if (valid != null) {
            val (plan, payment) = valid
            val service = repository.snapshot().services.first { it.id == payment.serviceId }
            val latest = repository.plans().filter { it.paymentId == payment.id && it.revision == plan.revision &&
                !it.cancelled && it.fireAt <= clock.instant() }.maxByOrNull { it.fireAt }
            if (plan.syncState != "DELIVERED" && plan.fireAt <= clock.instant() && latest?.id == id &&
                clock.instant() < calendar.endOfWindow(service, payment.period)) {
                repository.markPlan(id, if (scheduler.notify(payment, plan.revision)) "DELIVERED" else "BLOCKED")
            }
        }
        refreshInternal()
        Unit
    }
}
