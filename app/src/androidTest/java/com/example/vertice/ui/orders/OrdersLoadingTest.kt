package com.example.vertice.ui.orders

import androidx.test.platform.app.InstrumentationRegistry
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.*
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.concurrent.atomic.AtomicInteger

class OrdersLoadingTest {
    @Test fun overlappingRefreshesCoalesceAndLoadingEnds() = runBlocking {
        val repository = DelayedRepository(150)
        val viewModel = create(repository, 5_000)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { repeat(5) { viewModel.refresh() } }
        val result = withTimeout(5_000) { viewModel.uiState.first { !it.busy } }
        assertEquals(1, repository.calls.get())
        assertNull(result.error)
        assertEquals(1, result.catalog.size)
    }
    @Test fun timedOutVerificationStopsSpinnerAndCanRecoverWithoutLosingRecords() = runBlocking {
        val repository = DelayedRepository(500)
        val viewModel = create(repository, 50)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { viewModel.refresh() }
        val failed = withTimeout(5_000) { viewModel.uiState.first { !it.busy } }
        assertTrue(failed.verificationFailed)
        assertNotNull(failed.error)
        assertNotNull(failed.diagnostic)
        repository.delayMillis = 0
        InstrumentationRegistry.getInstrumentation().runOnMainSync { viewModel.refresh() }
        val recovered = withTimeout(5_000) { viewModel.uiState.first { !it.busy && !it.verificationFailed } }
        assertEquals("Proveedor", recovered.catalog.single().supplier.name)
    }
    private fun create(repository: DelayedRepository, timeout: Long): OrdersViewModel {
        val clock = Clock.systemUTC()
        val cases = OrderUseCases(repository, ReminderReconciler(repository, object : ReminderScheduler {
            override fun diagnose(): String? = null
            override fun schedule(plan: ReminderPlan): String? = null
            override fun cancel(plan: ReminderPlan) {}
            override fun dismiss(sourceId: String) {}
            override fun notify(order: OrderOccurrence) = true
        }, clock))
        return OrdersViewModel(cases, clock, timeout)
    }
    private class DelayedRepository(var delayMillis: Long) : OrderRepository {
        val calls = AtomicInteger()
        override suspend fun initialize() {}
        override suspend fun generateOccurrences() { calls.incrementAndGet(); delay(delayMillis) }
        override suspend fun snapshot() = OrdersSnapshot(listOf(Supplier("s", "Proveedor", setOf(DayOfWeek.TUESDAY))))
        override suspend fun saveSupplier(supplier: Supplier) {}
        override suspend fun deactivateSupplier(id: String) {}
        override suspend fun resolveAndQueueCancellation(id: String, response: OrderStatus) = true
        override suspend fun plans() = emptyList<ReminderPlan>()
        override suspend fun validPlan(id: String): Pair<ReminderPlan, OrderOccurrence>? = null
        override suspend fun markPlan(id: String, state: String) {}
    }
}
