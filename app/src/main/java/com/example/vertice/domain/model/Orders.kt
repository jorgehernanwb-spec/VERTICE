package com.example.vertice.domain.model

import java.time.*

data class Supplier(
    val id: String,
    val name: String,
    val deliveryDays: Set<DayOfWeek>,
    val notificationTime: LocalTime = LocalTime.of(22, 0),
    val active: Boolean = true,
    val revision: Int = 0
)

enum class OrderStatus(val label: String) {
    PENDING("Pendiente"), DONE("Pedido realizado"), NOT_NEEDED("No necesito pedir")
}

data class OrderOccurrence(
    val id: String, val supplierId: String, val deliveryDate: LocalDate,
    val nameSnapshot: String, val status: OrderStatus, val revision: Int, val scheduled: Boolean = true
)

data class OrderHistory(val orderId: String, val name: String, val deliveryDate: LocalDate,
    val result: OrderStatus, val respondedAt: Instant)

data class ReminderPlan(val id: String, val orderId: String, val fireAt: Instant,
    val revision: Int, val cancelled: Boolean, val syncState: String)

data class OrdersSnapshot(
    val suppliers: List<Supplier> = emptyList(),
    val orders: List<OrderOccurrence> = emptyList(),
    val history: List<OrderHistory> = emptyList()
)
