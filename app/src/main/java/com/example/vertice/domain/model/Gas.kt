package com.example.vertice.domain.model

import java.time.*

data class GasCycle(val id: String, val installedAt: Instant, val endedAt: Instant? = null, val capacityKg: Int = 45)
data class GasSettings(val advanceDays: Int? = null, val time: LocalTime? = null, val revision: Int = 0,
    val zone: String = ZoneId.systemDefault().id) {
    val configured: Boolean get() = advanceDays != null && time != null
}
data class GasPlan(val id: String, val cycleId: String, val fireAt: Instant, val revision: Int,
    val cancelled: Boolean = false, val syncState: String = "PENDING")
data class GasSnapshot(val cycles: List<GasCycle> = emptyList(), val settings: GasSettings = GasSettings(),
    val plans: List<GasPlan> = emptyList())
data class GasStatistics(val average: Duration?, val completedCycles: Int, val nextChange: Instant?)
data class GasOverview(val data: GasSnapshot, val statistics: GasStatistics,
    val reminderStatus: String, val diagnostic: String?)
