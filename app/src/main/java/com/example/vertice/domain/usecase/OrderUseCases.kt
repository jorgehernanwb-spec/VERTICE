package com.example.vertice.domain.usecase

import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.*

class ReminderReconciler(
    private val repository: OrderRepository,
    private val scheduler: ReminderScheduler,
    private val clock: Clock,
    private val calendar: OrderCalendar = OrderCalendar()
) {
    suspend fun reconcile(): String? {
        scheduler.ensureRecovery()
        var diagnostic = scheduler.diagnose()
        for (plan in repository.plans()) {
            val valid = repository.validPlan(plan.id)
            when {
                valid == null -> {
                    scheduler.cancel(plan)
                    scheduler.dismiss(plan.orderId)
                    repository.markPlan(plan.id, "CANCELLED")
                }
                plan.syncState == "DELIVERED" -> scheduler.cancel(plan)
                !plan.fireAt.isAfter(clock.instant()) -> {
                    scheduler.cancel(plan)
                    if (plan.syncState != "DELIVERED") repository.markPlan(plan.id, "EXPIRED")
                }
                else -> {
                    val error = scheduler.schedule(plan)
                    if (error != null) diagnostic = error
                    repository.markPlan(plan.id, if (error == null) "SCHEDULED" else "BLOCKED")
                }
            }
        }
        return diagnostic
    }

    suspend fun receive(id: String) {
        val (plan, order) = repository.validPlan(id) ?: return
        if (plan.syncState == "DELIVERED" || plan.fireAt.isAfter(clock.instant())) return
        val windowEnd = calendar.resolveLocal(order.deliveryDate.atTime(2, 0))
        val nowMinute = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MINUTES)
        val latestDue = repository.plans().filter {
            it.orderId == order.id && it.revision == plan.revision && !it.cancelled && !it.fireAt.isAfter(clock.instant())
        }.maxByOrNull { it.fireAt }
        // Precisión de minuto para el aviso de las 02:00; nunca reproducir los anteriores en ráfaga.
        if (nowMinute.isAfter(windowEnd) || latestDue?.id != id) {
            repository.markPlan(id, "EXPIRED")
            return
        }
        if (scheduler.notify(order)) repository.markPlan(id, "DELIVERED")
        else repository.markPlan(id, "BLOCKED")
    }
}

class OrderUseCases(
    private val repository: OrderRepository,
    private val reconciler: ReminderReconciler,
    private val calendar: OrderCalendar = OrderCalendar()
) {
    private val mutex = Mutex()
    suspend fun refresh(): Pair<OrdersSnapshot, String?> = mutex.withLock { refreshInternal() }
    private suspend fun refreshInternal(): Pair<OrdersSnapshot, String?> {
        repository.initialize()
        repository.generateOccurrences()
        val diagnostic = reconciler.reconcile()
        return repository.snapshot() to diagnostic
    }
    suspend fun save(supplier: Supplier): Pair<OrdersSnapshot, String?> = mutex.withLock {
        calendar.validate(supplier)
        repository.saveSupplier(supplier)
        refreshInternal()
    }
    suspend fun deactivate(id: String): Pair<OrdersSnapshot, String?> = mutex.withLock {
        repository.deactivateSupplier(id)
        refreshInternal()
    }
    suspend fun resolve(id: String, response: OrderStatus): Pair<OrdersSnapshot, String?> = mutex.withLock {
        repository.resolveAndQueueCancellation(id, response)
        refreshInternal()
    }
    suspend fun respondFromReminder(orderId: String, revision: Int, response: OrderStatus) = mutex.withLock {
        require(response != OrderStatus.PENDING)
        // Al cambiar de zona se invalida primero la revisión del PendingIntent antiguo.
        repository.initialize()
        repository.generateOccurrences()
        val data = repository.snapshot()
        data.orders.firstOrNull { order -> order.id == orderId && order.revision == revision &&
            order.scheduled && order.status == OrderStatus.PENDING && data.suppliers.any {
                it.id == order.supplierId && it.active && it.revision == revision
            }
        }?.let { order ->
            repository.resolveAndQueueCancellation(order.id, response)
        }
        refreshInternal()
        Unit
    }
    suspend fun receive(id: String) = mutex.withLock {
        repository.initialize()
        repository.generateOccurrences()
        reconciler.receive(id)
        refreshInternal()
        Unit
    }
}
