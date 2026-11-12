package com.example.vertice.ui.orders

import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.OrderCalendar
import java.time.*
import java.time.temporal.ChronoUnit

data class SupplierCardState(val supplier: Supplier, val name: String, val activeOrder: OrderOccurrence?)

fun prepareSupplierCatalog(data: OrdersSnapshot, now: Instant, calendar: OrderCalendar): List<SupplierCardState> =
    data.suppliers.filter { it.active }.distinctBy { it.id }.map { supplier ->
        val active = data.orders.filter { order ->
            if (order.supplierId != supplier.id || order.status != OrderStatus.PENDING || !order.scheduled ||
                order.revision != supplier.revision) return@filter false
            val start = calendar.resolveLocal(calendar.orderDate(order.deliveryDate).atTime(supplier.notificationTime))
            val end = calendar.resolveLocal(order.deliveryDate.atTime(2, 0))
            !now.isBefore(start) && !now.truncatedTo(ChronoUnit.MINUTES).isAfter(end)
        }.maxByOrNull { it.deliveryDate }
        val name = if (supplier.id == "initial-monkey" && supplier.name == "Monkey / IceMonkey") "Monkey" else supplier.name
        SupplierCardState(supplier, name, active)
    }
