package com.example.vertice.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.*

data class HistoryUiState(val events: List<HistoryEntry> = emptyList(), val category: RecordCategory? = null,
    val from: String = "", val through: String = "", val busy: Boolean = true, val error: String? = null)
class HistoryViewModel(private val load: LoadHistoryUseCase) : ViewModel() {
    private var all = emptyList<HistoryEntry>()
    private val mutable = MutableStateFlow(HistoryUiState())
    val uiState = mutable.asStateFlow()
    fun refresh() {
        viewModelScope.launch {
            mutable.value = mutable.value.copy(busy = true)
            try { all = load.execute(); applyFilters(mutable.value.category, mutable.value.from, mutable.value.through) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { mutable.value = mutable.value.copy(busy = false, error = error.message ?: "No se pudo consultar el historial.") }
        }
    }
    fun category(category: RecordCategory?) = applyFilters(category, mutable.value.from, mutable.value.through)
    fun period(from: String, through: String) = applyFilters(mutable.value.category, from, through)
    private fun applyFilters(category: RecordCategory?, from: String, through: String) {
        try {
            val events = filterHistory(all, category, from.takeIf { it.isNotBlank() }?.let(LocalDate::parse),
                through.takeIf { it.isNotBlank() }?.let(LocalDate::parse), ZoneId.systemDefault())
            mutable.value = HistoryUiState(events, category, from, through, busy = false)
        } catch (_: java.time.format.DateTimeParseException) {
            mutable.value = mutable.value.copy(busy = false, error = "Usa fechas válidas en formato AAAA-MM-DD.")
        } catch (invalid: IllegalArgumentException) { mutable.value = mutable.value.copy(busy = false, error = invalid.message) }
    }
}
