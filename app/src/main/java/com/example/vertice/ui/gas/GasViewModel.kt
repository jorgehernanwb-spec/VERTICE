package com.example.vertice.ui.gas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

data class GasHistoryRow(val cycle: GasCycle, val installedText: String, val endedText: String, val durationDays: String)
data class GasUiState(val overview: GasOverview? = null, val busy: Boolean = true, val error: String? = null,
    val averageDays: String? = null, val installedText: String? = null, val estimateText: String? = null,
    val history: List<GasHistoryRow> = emptyList(), val reminderDateText: String? = null)

fun gasDateText(instant: Instant): String = instant.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))
fun gasDays(duration: Duration): String = String.format(Locale.getDefault(), "%.1f", duration.toMillis() / 86_400_000.0)
fun presentGas(overview: GasOverview): GasUiState = GasUiState(overview, false,
    averageDays = overview.statistics.average?.let(::gasDays),
    installedText = overview.data.cycles.singleOrNull { it.endedAt == null }?.installedAt?.let(::gasDateText),
    estimateText = overview.statistics.nextChange?.let(::gasDateText),
    history = overview.data.cycles.filter { it.endedAt != null }.sortedByDescending { it.installedAt }.map {
        GasHistoryRow(it, gasDateText(it.installedAt), gasDateText(it.endedAt!!), gasDays(Duration.between(it.installedAt, it.endedAt)))
    }, reminderDateText = overview.data.plans.firstOrNull { !it.cancelled && it.revision == overview.data.settings.revision &&
        it.syncState == "SCHEDULED" }?.fireAt?.let(::gasDateText))

class GasViewModel(private val cases: GasUseCases) : ViewModel() {
    private val mutable = MutableStateFlow(GasUiState())
    val uiState = mutable.asStateFlow()
    fun refresh() = execute { cases.refresh() }
    fun showError(message: String) { mutable.value = mutable.value.copy(error = message) }
    fun saveDate(target: String, requestId: String, date: String, time: String, done: () -> Unit) = execute(done) {
        val instant = OrderCalendar().resolveLocal(LocalDate.parse(date).atTime(LocalTime.parse(time)))
        if (target == "new") cases.register(requestId, instant) else cases.correct(target, instant)
    }
    fun configure(days: Int?, time: LocalTime?, done: () -> Unit) = execute(done) { cases.configure(days, time) }
    private fun execute(done: () -> Unit = {}, operation: suspend () -> GasOverview) {
        viewModelScope.launch {
            mutable.value = mutable.value.copy(busy = true, error = null)
            try { mutable.value = presentGas(operation()); done() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: java.time.format.DateTimeParseException) {
                mutable.value = mutable.value.copy(busy = false, error = "Ingresa una fecha AAAA-MM-DD y una hora HH:mm:ss válidas.")
            }
            catch (error: Exception) { mutable.value = mutable.value.copy(busy = false, error = error.message ?: "No se pudo guardar el registro de gas.") }
        }
    }
}
