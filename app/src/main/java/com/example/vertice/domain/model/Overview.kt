package com.example.vertice.domain.model

import java.time.Instant

enum class RecordCategory(val label: String) { ORDERS("Pedidos"), PAYMENTS("Pagos"), GAS("Gas") }
data class AppSnapshot(val orders: OrdersSnapshot, val payments: PaymentsSnapshot, val gas: GasSnapshot,
    val orderPlans: List<ReminderPlan>, val paymentPlans: List<PaymentPlan>)
data class HistoryEntry(val id: String, val category: RecordCategory, val occurredAt: Instant,
    val title: String, val description: String)
data class DevicePermissions(val notificationsAllowed: Boolean, val exactAlarmsAllowed: Boolean,
    val blockedChannels: Set<RecordCategory> = emptySet())
enum class ReminderState(val label: String) {
    ACTIVE("Activos"), BLOCKED("Bloqueados"), CONFIGURATION("Por configurar"), WAITING("En espera"), DELIVERED("Emitido")
}
data class ReminderStatus(val id: String, val category: RecordCategory, val name: String,
    val state: ReminderState, val explanation: String)
data class SettingsOverview(val permissions: DevicePermissions, val reminders: List<ReminderStatus>)
