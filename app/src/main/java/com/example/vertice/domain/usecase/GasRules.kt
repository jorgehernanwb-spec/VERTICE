package com.example.vertice.domain.usecase

import com.example.vertice.domain.model.*
import java.time.*
import kotlin.math.roundToLong

object GasRules {
    fun statistics(cycles: List<GasCycle>, now: Instant): GasStatistics {
        val durations = cycles.mapNotNull { cycle ->
            val end = cycle.endedAt
            if (cycle.capacityKg != 45 || end == null || end <= cycle.installedAt || end > now) null
            else Duration.between(cycle.installedAt, end).toMillis()
        }
        val average = durations.takeIf { it.isNotEmpty() }?.let { Duration.ofMillis(it.average().roundToLong()) }
        val current = cycles.singleOrNull { it.endedAt == null }
        return GasStatistics(average, durations.size, if (current != null && average != null)
            current.installedAt.plus(average) else null)
    }
    fun validateSettings(settings: GasSettings) {
        require((settings.advanceDays == null) == (settings.time == null)) { "Configura anticipación y hora juntas." }
        require(settings.advanceDays == null || settings.advanceDays >= 0) { "La anticipación no puede ser negativa." }
        require(settings.time == null || (settings.time.second == 0 && settings.time.nano == 0)) { "Usa una hora en formato HH:mm." }
    }
    fun reminderAt(statistics: GasStatistics, settings: GasSettings, calendar: OrderCalendar): Instant? {
        validateSettings(settings)
        val estimate = statistics.nextChange ?: return null
        if (!settings.configured) return null
        val date = estimate.atZone(calendar.zone).toLocalDate().minusDays(settings.advanceDays!!.toLong())
        val reminder = calendar.resolveLocal(date.atTime(settings.time!!))
        return reminder.takeIf { it <= estimate }
    }
    fun validateNew(cycles: List<GasCycle>, instant: Instant, now: Instant) {
        require(instant <= now) { "La fecha de instalación no puede ser futura." }
        val current = cycles.singleOrNull { it.endedAt == null }
        require(current == null || instant >= current.installedAt) { "El cambio no puede ser anterior al inicio del cilindro vigente." }
    }
    fun validateCorrection(cycles: List<GasCycle>, id: String, instant: Instant, now: Instant) {
        require(instant <= now) { "La fecha corregida no puede ser futura." }
        val ordered = cycles.sortedBy { it.installedAt }
        val index = ordered.indexOfFirst { it.id == id }
        require(index >= 0) { "Ciclo no encontrado." }
        require(index == 0 || instant > ordered[index - 1].installedAt) { "La instalación debe ser posterior a la del ciclo anterior." }
        require(index == ordered.lastIndex || instant < ordered[index + 1].installedAt) { "La instalación debe ser anterior a la del siguiente ciclo." }
    }
}
