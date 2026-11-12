package com.example.vertice.domain.usecase

import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.*
import java.time.*

fun unifiedHistory(data: AppSnapshot): List<HistoryEntry> = buildList {
    data.orders.history.forEach {
        add(HistoryEntry("order:${it.orderId}", RecordCategory.ORDERS, it.respondedAt, it.result.label,
            "${it.name} · reparto ${it.deliveryDate}"))
    }
    data.payments.history.forEach {
        add(HistoryEntry("payment:${it.paymentId}", RecordCategory.PAYMENTS, it.paidAt, "Pago confirmado",
            "${it.name} · mes ${it.period}"))
    }
    data.gas.cycles.sortedBy { it.installedAt }.forEachIndexed { index, cycle ->
        add(HistoryEntry("gas:${cycle.id}", RecordCategory.GAS, cycle.installedAt,
            if (index == 0) "Instalación inicial" else "Cambio de cilindro",
            "Gas de ${cycle.capacityKg} kg · ${if (cycle.endedAt == null) "cilindro en uso" else "ciclo completado"}"))
    }
}.distinctBy { it.id }.sortedWith(compareByDescending<HistoryEntry> { it.occurredAt }.thenBy { it.id })

fun filterHistory(entries: List<HistoryEntry>, category: RecordCategory?, from: LocalDate?, through: LocalDate?, zone: ZoneId): List<HistoryEntry> {
    require(from == null || through == null || from <= through) { "La fecha inicial debe ser anterior o igual a la final." }
    return entries.filter {
        val date = it.occurredAt.atZone(zone).toLocalDate()
        (category == null || category == it.category) && (from == null || date >= from) && (through == null || date <= through)
    }
}
class LoadHistoryUseCase(private val repository: OverviewRepository) {
    suspend fun execute(): List<HistoryEntry> = unifiedHistory(repository.read())
}

fun reminderStatuses(data: AppSnapshot, permissions: DevicePermissions, now: Instant): List<ReminderStatus> = buildList {
    fun classify(id: String, category: RecordCategory, name: String, states: List<String>,
        configuration: String? = null, waiting: String? = null): ReminderStatus {
        val blocked = !permissions.notificationsAllowed || !permissions.exactAlarmsAllowed || category in permissions.blockedChannels
        val state = when {
            configuration != null -> ReminderState.CONFIGURATION
            waiting != null -> ReminderState.WAITING
            blocked || "BLOCKED" in states -> ReminderState.BLOCKED
            "SCHEDULED" in states -> ReminderState.ACTIVE
            "DELIVERED" in states -> ReminderState.DELIVERED
            else -> ReminderState.WAITING
        }
        val explanation = configuration ?: waiting ?: when (state) {
            ReminderState.BLOCKED -> when {
                !permissions.notificationsAllowed -> "Android bloquea las notificaciones."
                !permissions.exactAlarmsAllowed -> "Android no permite las alarmas exactas."
                category in permissions.blockedChannels -> "El canal de este módulo está desactivado."
                else -> "Android no pudo completar la programación."
            }
            ReminderState.ACTIVE -> "Hay avisos futuros programados; Android puede limitar la entrega."
            ReminderState.DELIVERED -> "El aviso del ciclo vigente ya fue emitido."
            else -> "No hay avisos futuros programados en este momento."
        }
        return ReminderStatus(id, category, name, state, explanation)
    }
    data.orders.suppliers.filter { it.active }.forEach { supplier ->
        val ids = data.orders.orders.filter { it.supplierId == supplier.id && it.status == OrderStatus.PENDING &&
            it.scheduled && it.revision == supplier.revision }.map { it.id }.toSet()
        val states = data.orderPlans.filter { !it.cancelled && it.orderId in ids && it.revision == supplier.revision && it.fireAt > now }.map { it.syncState }
        add(classify("order:${supplier.id}", RecordCategory.ORDERS, supplier.name, states,
            configuration = if (supplier.deliveryDays.isEmpty()) "Configura los días de reparto." else null))
    }
    data.payments.services.forEach { service ->
        val ids = data.payments.occurrences.filter { it.serviceId == service.id && !it.paid }.map { it.id }.toSet()
        val states = data.paymentPlans.filter { !it.cancelled && it.paymentId in ids && it.revision == service.revision && it.fireAt > now }.map { it.syncState }
        add(classify("payment:${service.id}", RecordCategory.PAYMENTS, service.name, states,
            configuration = if (!service.configured) "Horario por configurar" else null))
    }
    val gas = data.gas
    val current = gas.cycles.singleOrNull { it.endedAt == null }
    val statistics = GasRules.statistics(gas.cycles, now)
    val states = gas.plans.filter { !it.cancelled && it.cycleId == current?.id && it.revision == gas.settings.revision &&
        (it.fireAt > now || it.syncState == "DELIVERED") }.map { it.syncState }
    add(classify("gas", RecordCategory.GAS, "Gas de 45 kg", states,
        configuration = if (!gas.settings.configured) "Configura anticipación y hora." else null,
        waiting = if (gas.settings.configured && statistics.nextChange == null) "Sin datos suficientes para estimar el próximo cambio." else null))
}
class LoadSettingsUseCase(private val repository: OverviewRepository, private val permissions: PermissionStatus,
    private val clock: Clock) {
    suspend fun execute(): SettingsOverview {
        val access = permissions.read()
        return SettingsOverview(access, reminderStatuses(repository.read(), access, clock.instant()))
    }
}
