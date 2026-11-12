package com.example.vertice.domain.repository

import com.example.vertice.domain.model.*
import java.time.Instant

interface OrderRepository {
    suspend fun initialize()
    suspend fun snapshot(): OrdersSnapshot
    suspend fun saveSupplier(supplier: Supplier)
    suspend fun deactivateSupplier(id: String)
    suspend fun generateOccurrences()
    suspend fun resolveAndQueueCancellation(id: String, response: OrderStatus): Boolean
    suspend fun plans(): List<ReminderPlan>
    suspend fun validPlan(id: String): Pair<ReminderPlan, OrderOccurrence>?
    suspend fun markPlan(id: String, state: String)
}

interface ReminderScheduler : AlarmScheduler<ReminderPlan> {
    fun notify(order: OrderOccurrence): Boolean
}
