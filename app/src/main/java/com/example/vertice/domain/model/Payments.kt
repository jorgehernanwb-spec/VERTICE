package com.example.vertice.domain.model

import java.time.*

data class PaymentService(val id: String, val name: String, val startDay: Int, val endDay: Int,
    val time: LocalTime? = null, val frequencyDays: Int? = null, val revision: Int = 0) {
    val configured: Boolean get() = time != null && frequencyDays != null
}
data class PaymentOccurrence(val id: String, val serviceId: String, val period: YearMonth,
    val nameSnapshot: String, val paid: Boolean)
data class PaymentPlan(val id: String, val paymentId: String, val fireAt: Instant,
    val revision: Int, val cancelled: Boolean = false, val syncState: String = "PENDING")
data class PaymentHistory(val paymentId: String, val name: String, val period: YearMonth, val paidAt: Instant)
data class PaymentsSnapshot(val services: List<PaymentService> = emptyList(),
    val occurrences: List<PaymentOccurrence> = emptyList(), val history: List<PaymentHistory> = emptyList())
