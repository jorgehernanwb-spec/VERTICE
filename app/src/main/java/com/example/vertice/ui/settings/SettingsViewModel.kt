package com.example.vertice.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vertice.domain.model.SettingsOverview
import com.example.vertice.domain.usecase.LoadSettingsUseCase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class SettingsUiState(val overview: SettingsOverview? = null, val busy: Boolean = true, val error: String? = null)
class SettingsViewModel(private val load: LoadSettingsUseCase, private val reconcile: suspend () -> Unit) : ViewModel() {
    private val mutable = MutableStateFlow(SettingsUiState())
    val uiState = mutable.asStateFlow()
    fun refresh() {
        viewModelScope.launch {
            mutable.value = mutable.value.copy(busy = true, error = null)
            var failure: String? = null
            try { reconcile() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { failure = "No se pudo completar la conciliación. Consulta el estado de cada módulo." }
            try { mutable.value = SettingsUiState(load.execute(), false, failure) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { mutable.value = SettingsUiState(busy = false, error = error.message ?: "No se pudo comprobar Android.") }
        }
    }
    fun showError(message: String) { mutable.value = mutable.value.copy(error = message) }
}
