package com.example.vertice.data.repository

import androidx.room.withTransaction
import com.example.vertice.data.local.*
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.OrderRepository
import com.example.vertice.domain.usecase.OrderCalendar
import com.example.vertice.domain.usecase.OrderResponsePolicy
import java.time.*

class RoomOrderRepository(
    private val db: OrdersDatabase,
    private val clock: Clock,
    private val calendar: OrderCalendar = OrderCalendar()
) : OrderRepository {
    private val dao = db.ordersDao()

    override suspend fun initialize() = db.withTransaction {
        if (dao.metadata("suppliers_v1") == null) {
            val daily = (1..6).map(DayOfWeek::of).toSet()
            listOf(
                Supplier("initial-edelstoff", "Edelstoff", setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY)),
                Supplier("initial-destilados", "Destilados", daily),
                Supplier("initial-monkey", "Monkey / IceMonkey", daily),
                Supplier("initial-campfrut", "Campfrut", daily)
            ).forEach { supplier ->
                dao.insertSupplier(supplier.entity())
                dao.insertDays(supplier.deliveryDays.map { SupplierDayEntity(supplier.id, it.value) })
            }
            dao.insertMetadata(MetadataEntity("suppliers_v1"))
        }
    }

    override suspend fun snapshot(): OrdersSnapshot = db.withTransaction {
        val days = dao.days().groupBy { it.supplierId }
        OrdersSnapshot(
            dao.suppliers().map { it.model(days[it.id].orEmpty()) },
            dao.orders().map { it.model() },
            dao.history().map { OrderHistory(it.orderId, it.name, LocalDate.parse(it.deliveryDate),
                OrderStatus.valueOf(it.result), Instant.ofEpochMilli(it.respondedAt)) }
        )
    }

    override suspend fun saveSupplier(supplier: Supplier) {
        calendar.validate(supplier)
        db.withTransaction {
            val previous = dao.supplier(supplier.id)
            val value = supplier.copy(name = supplier.name.trim(), revision = (previous?.revision ?: -1) + 1)
            if (previous == null) dao.insertSupplier(value.entity()) else dao.updateSupplier(value.entity())
            dao.deleteDays(value.id)
            dao.insertDays(value.deliveryDays.map { SupplierDayEntity(value.id, it.value) })
            dao.cancelSupplierPlans(value.id, clock.millis())
            dao.invalidateFutureOrders(value.id, LocalDate.now(clock.withZone(calendar.zone)).toString())
        }
    }

    override suspend fun deactivateSupplier(id: String) = db.withTransaction {
        val supplier = requireNotNull(dao.supplier(id)) { "Proveedor no encontrado." }
        dao.updateSupplier(supplier.copy(active = false, revision = supplier.revision + 1))
        dao.cancelSupplierPlans(id, clock.millis())
    }

    override suspend fun generateOccurrences() = db.withTransaction {
        val zone = calendar.zone
        val today = LocalDate.now(clock.withZone(zone))
        val previousZone = dao.latestPlanningZone()?.key?.split(":", limit = 3)?.last()
        // Los datos anteriores a esta versión se planificaban en Santiago. Se conserva cada
        // ocurrencia y respuesta; solo se invalidan las revisiones de programación anteriores.
        if ((previousZone ?: "America/Santiago") != zone.id) {
            for (supplier in dao.suppliers().filter { it.active }) {
                dao.updateSupplier(supplier.copy(revision = supplier.revision + 1))
                dao.cancelSupplierPlans(supplier.id, clock.millis())
            }
        }
        if (previousZone != zone.id) dao.insertMetadata(MetadataEntity(
            "orders_zone:${java.util.UUID.randomUUID()}:${zone.id}"))
        val days = dao.days().groupBy { it.supplierId }
        for (entity in dao.suppliers().filter { it.active }) {
            val supplier = entity.model(days[entity.id].orEmpty())
            // Incluye el reparto de hoy para los avisos de 00:00–02:00 y ocho días futuros.
            for (date in calendar.deliveryDates(supplier, today, today.plusDays(8))) {
                val id = "${supplier.id}:$date"
                dao.insertOrder(OrderEntity(id, supplier.id, date.toString(), supplier.name,
                    OrderStatus.PENDING.name, supplier.revision))
                val order = requireNotNull(dao.order(id))
                if (order.status != OrderStatus.PENDING.name) continue
                dao.reviseOrder(id, supplier.revision, supplier.name, today.toString())
                calendar.reminderTimes(date, supplier.notificationTime).filter { it.isAfter(clock.instant()) }
                    .forEach { time ->
                        val planId = "$id:${supplier.revision}:${time.toEpochMilli()}"
                        dao.insertPlan(PlanEntity(planId, id, time.toEpochMilli(), supplier.revision))
                    }
            }
        }
    }

    override suspend fun resolveAndQueueCancellation(id: String, response: OrderStatus): Boolean {
        require(response != OrderStatus.PENDING) { "Selecciona una respuesta válida." }
        return db.withTransaction {
            val order = requireNotNull(dao.order(id)) { "Pedido no encontrado." }
            val current = OrderStatus.valueOf(order.status)
            if (OrderResponsePolicy.respond(current, response) == current) return@withTransaction false
            if (dao.resolve(id, response.name) == 0) return@withTransaction false
            dao.insertHistory(HistoryEntity(order.id, order.nameSnapshot, order.deliveryDate,
                response.name, clock.millis()))
            dao.cancelOrderPlans(id)
            true
        }
    }

    override suspend fun plans(): List<ReminderPlan> = dao.plans().map { it.model() }

    override suspend fun validPlan(id: String): Pair<ReminderPlan, OrderOccurrence>? = db.withTransaction {
        val plan = dao.plan(id) ?: return@withTransaction null
        val order = dao.order(plan.orderId) ?: return@withTransaction null
        val supplier = dao.supplier(order.supplierId) ?: return@withTransaction null
        if (plan.cancelled || !order.scheduled || order.status != OrderStatus.PENDING.name || !supplier.active ||
            plan.revision != supplier.revision || plan.revision != order.revision) null
        else plan.model() to order.model()
    }

    override suspend fun markPlan(id: String, state: String) = dao.markPlan(id, state)

    private fun Supplier.entity() = SupplierEntity(id, name, notificationTime.toString(), active, revision)
    private fun SupplierEntity.model(days: List<SupplierDayEntity>) = Supplier(id, name,
        days.map { DayOfWeek.of(it.weekday) }.toSet(), LocalTime.parse(time), active, revision)
    private fun OrderEntity.model() = OrderOccurrence(id, supplierId, LocalDate.parse(deliveryDate),
        nameSnapshot, OrderStatus.valueOf(status), revision, scheduled)
    private fun PlanEntity.model() = ReminderPlan(id, orderId, Instant.ofEpochMilli(fireAt), revision, cancelled, syncState)
}
