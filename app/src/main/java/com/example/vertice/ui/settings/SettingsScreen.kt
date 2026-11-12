package com.example.vertice.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.vertice.domain.model.RecordCategory
import com.example.vertice.ui.components.*

@Composable
fun SettingsRoute(viewModel: SettingsViewModel, onConfigure: (RecordCategory) -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(viewModel, lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh() }
        lifecycle.addObserver(observer); viewModel.refresh()
        onDispose { lifecycle.removeObserver(observer) }
    }
    SettingsScreen(state, onConfigure) { ReminderPermissions(viewModel::refresh, viewModel::showError) }
}
@Composable
fun SettingsScreen(state: SettingsUiState, onConfigure: (RecordCategory) -> Unit, permissions: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxSize()) {
        CenteredTitle("Ajustes")
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).testTag("settings-list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            state.error?.let { item("error") { Text(it, color = MaterialTheme.colorScheme.error) } }
            item("permissions") {
                VerticePanel {
                    CenteredTitle("Permisos de Android")
                    if (state.busy) Text("Comprobando permisos y programación…") else state.overview?.permissions?.let {
                        Text("Notificaciones: ${if (it.notificationsAllowed) "permitidas" else "bloqueadas"}")
                        Text("Alarmas exactas: ${if (it.exactAlarmsAllowed) "disponibles" else "no disponibles"}")
                        it.blockedChannels.forEach { category -> Text("Canal desactivado: ${category.label}") }
                    }
                    Text("Abrir los ajustes no concede permisos. Se comprueban al volver. Android puede limitar la entrega aunque estén permitidos.")
                    permissions()
                }
            }
            item("configuration") {
                VerticePanel {
                    CenteredTitle("Horarios por módulo")
                    RecordCategory.entries.forEach { category ->
                        TextButton(onClick = { onConfigure(category) }) { Text("Horarios de ${category.label}") }
                    }
                    Text("Cada módulo conserva sus reglas y formularios. No existe un horario global.")
                }
            }
            items(if (state.busy) emptyList() else state.overview?.reminders.orEmpty(), key = { it.id }) { reminder ->
                VerticePanel {
                    CenteredTitle(reminder.name)
                    Text("${reminder.category.label} · ${reminder.state.label}", color = MaterialTheme.colorScheme.onSurface)
                    Text(reminder.explanation)
                }
            }
        }
    }
}
