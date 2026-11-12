package com.example.vertice.ui.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.vertice.domain.model.*
import com.example.vertice.ui.components.*
import java.time.ZoneId
import java.time.LocalDate
import androidx.compose.ui.semantics.*
import java.time.format.DateTimeFormatter

@Composable
fun HistoryRoute(viewModel: HistoryViewModel) {
    val state by viewModel.uiState.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(viewModel, lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh() }
        lifecycle.addObserver(observer); viewModel.refresh()
        onDispose { lifecycle.removeObserver(observer) }
    }
    HistoryScreen(state, viewModel::category, viewModel::period)
}
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun HistoryScreen(state: HistoryUiState, onCategory: (RecordCategory?) -> Unit, onPeriod: (String, String) -> Unit,
    today: LocalDate = LocalDate.now()) {
    var from by rememberSaveable(state.from) { mutableStateOf(state.from) }
    var through by rememberSaveable(state.through) { mutableStateOf(state.through) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var pickingFrom by rememberSaveable { mutableStateOf<Boolean?>(null) }
    Column(Modifier.fillMaxSize()) {
        CenteredTitle("Historial")
        (listOf<RecordCategory?>(null) + RecordCategory.entries).chunked(2).forEach { categories ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { category ->
                    FilterChip(modifier = Modifier.weight(1f), selected = state.category == category,
                        onClick = { onCategory(category) }, label = { Text(category?.label ?: "Todas") })
                }
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).testTag("history-list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item("period") {
                VerticePanel {
                    Text(if (state.from.isBlank() && state.through.isBlank()) "Todo el historial" else
                        "Período: ${state.from.ifBlank { "Sin inicio" }} — ${state.through.ifBlank { "Sin fin" }}")
                    TextButton(onClick = { advanced = !advanced }, modifier = Modifier.testTag("history-advanced-toggle").semantics {
                        stateDescription = if (advanced) "Expandidos" else "Contraídos"
                    }) { Text(if (advanced) "Ocultar filtros avanzados" else "Filtros avanzados") }
                    if (advanced) {
                    OutlinedButton(onClick = { pickingFrom = true }, modifier = Modifier.fillMaxWidth().semantics {
                        contentDescription = "Seleccionar fecha inicial"
                    }) { Text("Desde: ${from.ifBlank { "Sin límite" }}") }
                    OutlinedButton(onClick = { pickingFrom = false }, modifier = Modifier.fillMaxWidth().semantics {
                        contentDescription = "Seleccionar fecha final"
                    }) { Text("Hasta (inclusive): ${through.ifBlank { "Sin límite" }}") }
                    Row {
                        TextButton(onClick = { onPeriod(from, through) }) { Text("Aplicar período") }
                        TextButton(onClick = { from = ""; through = ""; onPeriod("", "") }) { Text("Limpiar período") }
                    }
                    }
                }
            }
            state.error?.let { item("error") { Text(it, color = MaterialTheme.colorScheme.error) } }
            if (!state.busy && state.events.isEmpty()) item("empty") { Text("No hay registros para estos filtros.") }
            items(state.events, key = { it.id }) { event ->
                VerticePanel {
                    CenteredTitle(event.title)
                    Text(event.category.label)
                    Text(event.occurredAt.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")))
                    Text(event.description)
                }
            }
        }
    }
    pickingFrom?.let { start ->
        val initial = (if (start) from else through).takeIf { it.isNotBlank() }?.let(LocalDate::parse) ?: today
        val picker = rememberDatePickerState(initialSelectedDateMillis = historyPickerMillis(initial))
        DatePickerDialog(onDismissRequest = { pickingFrom = null }, confirmButton = {
            TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                picker.selectedDateMillis?.let { millis ->
                    val date = historyPickerDate(millis).toString()
                    if (start) from = date else through = date
                }
                pickingFrom = null
            }) { Text("Confirmar fecha") }
        }, dismissButton = { TextButton(onClick = { pickingFrom = null }) { Text("Cancelar") } }) {
            DatePicker(state = picker, showModeToggle = true)
        }
    }
}
