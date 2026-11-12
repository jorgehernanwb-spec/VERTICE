package com.example.vertice.domain.usecase

import com.example.vertice.domain.model.*
import java.time.*

class OrderCalendar(private val zoneProvider: () -> ZoneId = { ZoneId.systemDefault() }) {
    constructor(zone: ZoneId) : this({ zone })
    val zone: ZoneId get() = zoneProvider()
    fun orderDate(deliveryDate: LocalDate): LocalDate = deliveryDate.minusDays(1)

    fun deliveryDates(supplier: Supplier, from: LocalDate, through: LocalDate): List<LocalDate> {
        if (!supplier.active) return emptyList()
        return generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(through) }
            .filter { it.dayOfWeek in supplier.deliveryDays }.toList()
    }

    fun reminderTimes(deliveryDate: LocalDate, firstTime: LocalTime = LocalTime.of(22, 0)): List<Instant> {
        val start = orderDate(deliveryDate).atTime(firstTime)
        val end = deliveryDate.atTime(2, 0)
        return generateSequence(start) { it.plusHours(1) }.takeWhile { !it.isAfter(end) }
            .map(::resolveLocal).distinct().toList()
    }

    fun resolveLocal(local: LocalDateTime): Instant {
        val offsets = zone.rules.getValidOffsets(local)
        return if (offsets.isEmpty()) zone.rules.getTransition(local)!!.dateTimeAfter.atZone(zone).toInstant()
        else local.toInstant(offsets.first())
    }

    fun validate(supplier: Supplier) {
        require(supplier.name.isNotBlank()) { "Ingresa el nombre del proveedor." }
        require(supplier.deliveryDays.isNotEmpty()) { "Selecciona al menos un día de reparto." }
        require(supplier.notificationTime.second == 0 && supplier.notificationTime.nano == 0)
    }
}
