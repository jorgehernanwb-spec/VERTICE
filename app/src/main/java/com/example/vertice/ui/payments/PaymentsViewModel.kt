package com.example.vertice.ui.payments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.*

data class PaymentCardState(val service: PaymentService, val payment: PaymentOccurrence?, val period: YearMonth,
    val windowMessage: String, val urgency: Float?, val configuration: String) {
    val canPay: Boolean get() = payment != null && !payment.paid && payment.period == period
}
fun preparePaymentCards(data: PaymentsSnapshot, clock: Clock, diagnostic: String? = null,
    calendar: PaymentCalendar = PaymentCalendar()): List<PaymentCardState> {
    val period = calendar.currentPeriod(clock)
    val day = LocalDate.now(clock.withZone(calendar.zone)).dayOfMonth
    return data.services.distinctBy { it.id }.map { service ->
        val payment = data.occurrences.find { it.serviceId == service.id && it.period == period }
        val inWindow = day in service.startDay..service.endDay
        PaymentCardState(service, payment, period, when {
            payment?.paid == true -> "Pagado este mes"
            day < service.startDay -> "Ventana aún no iniciada"
            day > service.endDay -> "Ventana de recordatorios finalizada"
            day == service.endDay -> "Último día de la ventana"
            else -> "Ventana activa · quedan ${service.endDay - day} días de ventana"
        }, if (service.id == "toteat" && inWindow && payment?.paid != true)
            (day - service.startDay).toFloat() / (service.endDay - service.startDay).coerceAtLeast(1) else null,
            when {
                !service.configured -> "Horario por configurar"
                diagnostic != null -> "Recordatorios bloqueados: $diagnostic"
                else -> "${service.time} · cada ${service.frequencyDays} día(s) desde el día ${service.startDay}"
            })
    }
}
data class PaymentsUiState(val data: PaymentsSnapshot = PaymentsSnapshot(), val busy: Boolean = true,
    val diagnostic: String? = null, val error: String? = null,
    val cards: List<PaymentCardState> = preparePaymentCards(data, Clock.systemUTC()))

class PaymentsViewModel(private val cases: PaymentUseCases, private val clock: Clock = Clock.systemUTC()) : ViewModel() {
    private val mutable = MutableStateFlow(PaymentsUiState())
    val uiState = mutable.asStateFlow()
    fun refresh() = execute { cases.refresh() }
    fun markPaid(id: String) = execute { cases.markCurrentPaid(id) }
    fun configure(id: String, time: LocalTime?, frequency: Int?, done: () -> Unit) = execute(done) { cases.configure(id, time, frequency) }
    fun showError(message: String) { mutable.value = mutable.value.copy(error = message) }
    private fun execute(done: () -> Unit = {}, operation: suspend () -> Pair<PaymentsSnapshot, String?>) {
        viewModelScope.launch {
            mutable.value = mutable.value.copy(busy = true, error = null)
            try {
                val (data, diagnostic) = operation()
                mutable.value = PaymentsUiState(data, false, diagnostic,
                    cards = preparePaymentCards(data, clock, diagnostic))
                done()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { mutable.value = mutable.value.copy(busy = false, error = error.message ?: "No se pudo guardar el pago.") }
        }
    }
}
