package com.example.vertice.data.repository

import androidx.room.withTransaction
import com.example.vertice.data.local.*
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.PaymentRepository
import com.example.vertice.domain.usecase.PaymentCalendar
import java.time.*
import java.util.UUID

class RoomPaymentRepository(private val db: OrdersDatabase, private val clock: Clock,
    private val calendar: PaymentCalendar = PaymentCalendar()) : PaymentRepository {
    private val dao = db.paymentsDao()
    override suspend fun initialize() = db.withTransaction {
        if (db.ordersDao().metadata("payments_v1") == null) {
            dao.insertService(PaymentServiceEntity("toteat", "Toteat", 5, 10, null, null, 0))
            dao.insertService(PaymentServiceEntity("internet", "Internet", 10, 15, null, null, 0))
            db.ordersDao().insertMetadata(MetadataEntity("payments_v1"))
        }
    }
    override suspend fun snapshot(): PaymentsSnapshot = db.withTransaction {
        PaymentsSnapshot(dao.services().map { it.model() }, dao.occurrences().map { it.model() },
            dao.history().map { PaymentHistory(it.paymentId, it.name, YearMonth.parse(it.period), Instant.ofEpochMilli(it.paidAt)) })
    }
    override suspend fun configure(id: String, time: LocalTime?, frequencyDays: Int?) = db.withTransaction {
        val service = requireNotNull(dao.service(id)) { "Servicio no encontrado." }
        calendar.validate(service.model().copy(time = time, frequencyDays = frequencyDays))
        dao.updateService(service.copy(time = time?.toString(), frequencyDays = frequencyDays, revision = service.revision + 1))
        dao.cancelService(id)
    }
    override suspend fun generate() = db.withTransaction {
        val zone = calendar.zone
        val previous = dao.latestZone()?.key?.split(":", limit = 3)?.last()
        if (previous != null && previous != zone.id) {
            dao.services().forEach {
                dao.updateService(it.copy(revision = it.revision + 1))
                dao.cancelService(it.id)
            }
        }
        if (previous != zone.id) db.ordersDao().insertMetadata(MetadataEntity("payments_zone:${UUID.randomUUID()}:${zone.id}"))
        val current = calendar.currentPeriod(clock)
        for (service in dao.services().map { it.model() }) {
            for (period in listOf(current, current.plusMonths(1))) {
                val id = "${service.id}:$period"
                dao.insertOccurrence(PaymentEntity(id, service.id, period.toString(), service.name, false))
                if (dao.occurrence(id)?.paid == true) continue
                calendar.times(service, period).filter { it.isAfter(clock.instant()) }.forEach { instant ->
                    dao.insertPlan(PaymentPlanEntity("$id:${service.revision}:${instant.toEpochMilli()}", id,
                        instant.toEpochMilli(), service.revision, false, "PENDING"))
                }
            }
        }
    }
    override suspend fun markPaidAndQueueCancellation(id: String): Boolean = db.withTransaction {
        val payment = requireNotNull(dao.occurrence(id)) { "Pago no encontrado." }
        require(YearMonth.parse(payment.period) <= calendar.currentPeriod(clock)) { "No se pueden marcar meses futuros como pagados." }
        if (dao.markPaid(id) == 0) return@withTransaction false
        dao.insertHistory(PaymentHistoryEntity(id, payment.nameSnapshot, payment.period, clock.millis()))
        dao.cancelPayment(id)
        true
    }
    override suspend fun plans() = dao.plans().map { it.model() }
    override suspend fun validPlan(id: String): Pair<PaymentPlan, PaymentOccurrence>? = db.withTransaction {
        val plan = dao.plan(id) ?: return@withTransaction null
        val payment = dao.occurrence(plan.paymentId) ?: return@withTransaction null
        val service = dao.service(payment.serviceId) ?: return@withTransaction null
        if (plan.cancelled || payment.paid || service.revision != plan.revision || !service.model().configured) null
        else plan.model() to payment.model()
    }
    override suspend fun markPlan(id: String, state: String) = dao.markPlan(id, state)
    private fun PaymentServiceEntity.model() = PaymentService(id, name, startDay, endDay,
        time?.let(LocalTime::parse), frequencyDays, revision)
    private fun PaymentEntity.model() = PaymentOccurrence(id, serviceId, YearMonth.parse(period), nameSnapshot, paid)
    private fun PaymentPlanEntity.model() = PaymentPlan(id, paymentId, Instant.ofEpochMilli(fireAt), revision, cancelled, syncState)
}
