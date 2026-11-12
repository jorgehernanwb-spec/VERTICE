package com.example.vertice.domain.repository

import com.example.vertice.domain.model.*
import java.time.*

interface GasRepository {
    suspend fun initialize()
    suspend fun snapshot(): GasSnapshot
    suspend fun register(requestId: String, installedAt: Instant)
    suspend fun correct(id: String, installedAt: Instant)
    suspend fun configure(advanceDays: Int?, time: LocalTime?)
    suspend fun generateReminder()
    suspend fun validPlan(id: String): Pair<GasPlan, GasCycle>?
    suspend fun markPlan(id: String, state: String)
}
interface GasScheduler : AlarmScheduler<GasPlan> {
    fun notify(cycle: GasCycle, estimatedChange: Instant): Boolean
}
