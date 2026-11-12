package com.example.vertice.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.example.vertice.data.local.OrdersDatabase
import com.example.vertice.data.local.MIGRATION_1_2
import com.example.vertice.data.local.MIGRATION_2_3
import com.example.vertice.data.repository.RoomGasRepository
import com.example.vertice.platform.reminders.AndroidGasScheduler
import com.example.vertice.platform.reminders.AndroidPermissionStatus
import com.example.vertice.data.repository.RoomOverviewRepository
import com.example.vertice.data.repository.RoomPaymentRepository
import com.example.vertice.platform.reminders.AndroidPaymentScheduler
import com.example.vertice.data.repository.RoomOrderRepository
import com.example.vertice.domain.usecase.*
import com.example.vertice.platform.reminders.AndroidOrderScheduler
import kotlinx.coroutines.*
import java.time.*

class VerticeApplication : Application() {
    val graph by lazy { OrdersGraph(this) }
}

class OrdersGraph(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val clock = Clock.systemUTC()
    private val db = Room.databaseBuilder(context, OrdersDatabase::class.java, "vertice-orders.db")
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
    private val repository = RoomOrderRepository(db, clock)
    private val scheduler = AndroidOrderScheduler(context)
    val orders = OrderUseCases(repository, ReminderReconciler(repository, scheduler, clock))
    private val paymentRepository = RoomPaymentRepository(db, clock)
    private val gasRepository = RoomGasRepository(db, clock)
    val payments = PaymentUseCases(paymentRepository, AndroidPaymentScheduler(context, scheduler::ensureRecovery), clock)
    val gas = GasUseCases(gasRepository, AndroidGasScheduler(context, scheduler::ensureRecovery), clock)
    private val overviewRepository = RoomOverviewRepository(db, repository, paymentRepository, gasRepository)
    val history = LoadHistoryUseCase(overviewRepository)
    val settings = LoadSettingsUseCase(overviewRepository, AndroidPermissionStatus(context), clock)
    suspend fun refreshAll() {
        try { orders.refresh() } finally {
            try { payments.refresh() } finally { gas.refresh() }
        }
    }
}
