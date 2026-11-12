package com.example.vertice.domain.repository

import com.example.vertice.domain.model.*

interface AlarmScheduler<P> {
    fun ensureRecovery() {}
    fun diagnose(): String?
    fun schedule(plan: P): String?
    fun cancel(plan: P)
    fun dismiss(sourceId: String)
}

interface PaymentScheduler : AlarmScheduler<PaymentPlan> {
    fun notify(payment: PaymentOccurrence, revision: Int): Boolean
}

interface PaymentRepository {
    suspend fun initialize()
    suspend fun snapshot(): PaymentsSnapshot
    suspend fun configure(id: String, time: java.time.LocalTime?, frequencyDays: Int?)
    suspend fun generate()
    suspend fun markPaidAndQueueCancellation(id: String): Boolean
    suspend fun plans(): List<PaymentPlan>
    suspend fun validPlan(id: String): Pair<PaymentPlan, PaymentOccurrence>?
    suspend fun markPlan(id: String, state: String)
}
