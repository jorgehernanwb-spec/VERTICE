package com.example.vertice.domain.usecase

import com.example.vertice.domain.model.PaymentService
import java.time.*

class PaymentCalendar(private val localTime: OrderCalendar = OrderCalendar()) {
    val zone: ZoneId get() = localTime.zone
    fun currentPeriod(clock: Clock): YearMonth = YearMonth.now(clock.withZone(zone))
    fun times(service: PaymentService, period: YearMonth): List<Instant> {
        if (!service.configured) return emptyList()
        validate(service)
        return (service.startDay..service.endDay step service.frequencyDays!!)
            .map { localTime.resolveLocal(period.atDay(it).atTime(service.time!!)) }.distinct()
    }
    fun validate(service: PaymentService) {
        require((service.time == null) == (service.frequencyDays == null)) { "Configura hora y frecuencia juntas." }
        require(service.frequencyDays == null || service.frequencyDays in 1..31) { "La frecuencia debe ser de 1 a 31 días." }
        require(service.time == null || (service.time.second == 0 && service.time.nano == 0)) { "Usa una hora en formato HH:mm." }
    }
    fun endOfWindow(service: PaymentService, period: YearMonth): Instant =
        localTime.resolveLocal(period.atDay(service.endDay).plusDays(1).atStartOfDay())
}
