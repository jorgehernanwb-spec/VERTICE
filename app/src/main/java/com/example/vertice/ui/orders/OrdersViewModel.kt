package com.example.vertice.ui.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.OrderUseCases
import com.example.vertice.domain.usecase.OrderCalendar
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.*
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

data class OrdersUiState(val data: OrdersSnapshot = OrdersSnapshot(), val busy: Boolean = true,
    val diagnostic: String? = null, val error: String? = null,
    val catalog: List<SupplierCardState> = prepareSupplierCatalog(data, java.time.Instant.now(), OrderCalendar()),
    val zone: String = ZoneId.systemDefault().id, val verificationFailed: Boolean = false)

class OrdersViewModel(private val useCases: OrderUseCases,
    private val clock: Clock = Clock.systemUTC(), private val verificationTimeoutMillis: Long = 15_000) : ViewModel() {
    private val mutableState = MutableStateFlow(OrdersUiState())
    val uiState = mutableState.asStateFlow()

    private var refreshJob: Job? = null
    private val operations = Mutex()
    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = execute(verification = true) { useCases.refresh() }
    }
    fun save(supplier: Supplier, onSaved: () -> Unit) = execute(onSaved) { useCases.save(supplier) }
    fun deactivate(id: String) = execute { useCases.deactivate(id) }
    fun resolve(id: String, response: OrderStatus) = execute { useCases.resolve(id, response) }
    fun clearError() { mutableState.value = mutableState.value.copy(error = null) }
    fun showError(message: String) { mutableState.value = mutableState.value.copy(error = message) }

    private fun execute(onSuccess: () -> Unit = {}, verification: Boolean = false,
        operation: suspend () -> Pair<OrdersSnapshot, String?>): Job = viewModelScope.launch {
        operations.withLock {
            mutableState.value = mutableState.value.copy(busy = true, error = null)
            try {
                val (data, diagnostic) = if (verification) withTimeout(verificationTimeoutMillis) { operation() } else operation()
                mutableState.value = OrdersUiState(data, busy = false, diagnostic = diagnostic,
                    catalog = prepareSupplierCatalog(data, clock.instant(), OrderCalendar()),
                    zone = ZoneId.systemDefault().id)
                onSuccess()
            } catch (_: TimeoutCancellationException) {
                mutableState.value = mutableState.value.copy(busy = false, verificationFailed = true,
                    diagnostic = "Estado pendiente de verificar. Revisa los permisos en Ajustes y vuelve a intentar.",
                    error = "La comprobación está tardando demasiado.")
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                mutableState.value = mutableState.value.copy(busy = false,
                    error = error.message ?: "No se pudo completar la operación. Intenta nuevamente.",
                    verificationFailed = verification || mutableState.value.verificationFailed)
            }
        }
    }
}
