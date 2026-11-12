package com.example.vertice.data.repository

import androidx.room.withTransaction
import com.example.vertice.data.local.*
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.GasRepository
import com.example.vertice.domain.usecase.*
import java.time.*

class RoomGasRepository(private val db: OrdersDatabase, private val clock: Clock,
    private val calendar: OrderCalendar = OrderCalendar()) : GasRepository {
    private val dao = db.gasDao()
    override suspend fun initialize() {
        dao.insertSettings(GasSettingsEntity(1, null, null, 0, calendar.zone.id))
    }
    override suspend fun snapshot(): GasSnapshot = db.withTransaction {
        GasSnapshot(dao.cycles().map { it.model() }, dao.settings()?.model() ?: GasSettings(), dao.plans().map { it.model() })
    }
    private suspend fun invalidate() {
        val settings = requireNotNull(dao.settings())
        dao.updateSettings(settings.copy(revision = settings.revision + 1))
        dao.cancelPlans()
    }
    override suspend fun register(requestId: String, installedAt: Instant) = db.withTransaction {
        require(requestId.isNotBlank())
        val instant = Instant.ofEpochMilli(installedAt.toEpochMilli())
        val existing = dao.cycle(requestId)
        if (existing != null) {
            require(existing.installedAt == instant.toEpochMilli()) { "La solicitud ya fue registrada con otra fecha." }
            return@withTransaction
        }
        val cycles = dao.cycles()
        GasRules.validateNew(cycles.map { it.model() }, instant, clock.instant())
        val active = cycles.singleOrNull { it.endedAt == null }
        if (active?.installedAt == instant.toEpochMilli()) return@withTransaction
        if (active != null) dao.updateCycle(active.copy(endedAt = instant.toEpochMilli(), activeSlot = null))
        dao.insertCycle(GasCycleEntity(requestId, instant.toEpochMilli(), null, 45, 1))
        invalidate()
    }
    override suspend fun correct(id: String, installedAt: Instant) = db.withTransaction {
        val instant = Instant.ofEpochMilli(installedAt.toEpochMilli())
        val cycles = dao.cycles()
        GasRules.validateCorrection(cycles.map { it.model() }, id, instant, clock.instant())
        val index = cycles.indexOfFirst { it.id == id }
        if (cycles[index].installedAt == instant.toEpochMilli()) return@withTransaction
        if (index > 0) dao.updateCycle(cycles[index - 1].copy(endedAt = instant.toEpochMilli()))
        dao.updateCycle(cycles[index].copy(installedAt = instant.toEpochMilli()))
        invalidate()
    }
    override suspend fun configure(advanceDays: Int?, time: LocalTime?) = db.withTransaction {
        val settings = requireNotNull(dao.settings())
        GasRules.validateSettings(settings.model().copy(advanceDays = advanceDays, time = time))
        dao.updateSettings(settings.copy(advanceDays = advanceDays, time = time?.toString(), revision = settings.revision + 1))
        dao.cancelPlans()
    }
    override suspend fun generateReminder() = db.withTransaction {
        var settings = requireNotNull(dao.settings())
        if (settings.zone != calendar.zone.id) {
            settings = settings.copy(zone = calendar.zone.id, revision = settings.revision + 1)
            dao.updateSettings(settings); dao.cancelPlans()
        }
        val cycles = dao.cycles().map { it.model() }
        val active = cycles.singleOrNull { it.endedAt == null } ?: return@withTransaction
        val statistics = GasRules.statistics(cycles, clock.instant())
        val target = GasRules.reminderAt(statistics, settings.model(), calendar) ?: return@withTransaction
        if (target <= clock.instant()) return@withTransaction
        val id = "${active.id}:${settings.revision}:${target.toEpochMilli()}"
        dao.insertPlan(GasPlanEntity(id, active.id, target.toEpochMilli(), settings.revision, false, "PENDING"))
    }
    override suspend fun validPlan(id: String): Pair<GasPlan, GasCycle>? = db.withTransaction {
        val plan = dao.plan(id) ?: return@withTransaction null
        val cycle = dao.cycle(plan.cycleId) ?: return@withTransaction null
        val settings = dao.settings() ?: return@withTransaction null
        if (plan.cancelled || cycle.endedAt != null || settings.revision != plan.revision || !settings.model().configured) null
        else plan.model() to cycle.model()
    }
    override suspend fun markPlan(id: String, state: String) = dao.markPlan(id, state)
    private fun GasCycleEntity.model() = GasCycle(id, Instant.ofEpochMilli(installedAt), endedAt?.let(Instant::ofEpochMilli), capacityKg)
    private fun GasSettingsEntity.model() = GasSettings(advanceDays, time?.let(LocalTime::parse), revision, zone)
    private fun GasPlanEntity.model() = GasPlan(id, cycleId, Instant.ofEpochMilli(fireAt), revision, cancelled, syncState)
}
