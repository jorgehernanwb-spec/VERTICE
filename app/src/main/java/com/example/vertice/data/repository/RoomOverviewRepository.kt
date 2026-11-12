package com.example.vertice.data.repository

import androidx.room.withTransaction
import com.example.vertice.data.local.OrdersDatabase
import com.example.vertice.domain.model.AppSnapshot
import com.example.vertice.domain.repository.*

class RoomOverviewRepository(private val db: OrdersDatabase, private val orders: OrderRepository,
    private val payments: PaymentRepository, private val gas: GasRepository) : OverviewRepository {
    override suspend fun read(): AppSnapshot = db.withTransaction {
        AppSnapshot(orders.snapshot(), payments.snapshot(), gas.snapshot(), orders.plans(), payments.plans())
    }
}
