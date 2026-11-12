package com.example.vertice.ui.gas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.vertice.domain.model.GasCycle
import com.example.vertice.domain.model.GasSettings
import com.example.vertice.domain.usecase.GasRules
import com.example.vertice.ui.components.*
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.UUID
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.provider.Settings

@Composable
fun GasRoute(viewModel: GasViewModel, onSettings: () -> Unit = {}, configureOnOpen: Boolean = false) {
    val state by viewModel.uiState.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    DisposableEffect(lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh() }
        lifecycle.addObserver(observer); viewModel.refresh()
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(lifecycle, viewModel) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { delay(60_000); viewModel.refresh() }
        }
    }
    GasScreen(state, viewModel::saveDate, viewModel::configure, configureOnOpen, onTimeSettings = {
        try { context.startActivity(Intent(Settings.ACTION_DATE_SETTINGS)) }
        catch (_: android.content.ActivityNotFoundException) { viewModel.showError("Abre Fecha y hora en los ajustes de Android.") }
    }) {
        TextButton(onClick = onSettings) { Text("Revisar permisos en Ajustes") }
    }
}

@Composable
fun GasScreen(state: GasUiState,
    onSaveDate: (String, String, String, String, () -> Unit) -> Unit,
    onConfigure: (Int?, LocalTime?, () -> Unit) -> Unit,
    configureOnOpen: Boolean = false,
    onTimeSettings: () -> Unit = {},
    permissions: @Composable () -> Unit = {}) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var configuring by rememberSaveable(configureOnOpen) { mutableStateOf(configureOnOpen) }
    val overview = state.overview
    val current = overview?.data?.cycles?.singleOrNull { it.endedAt == null }
    Column(Modifier.fillMaxSize()) {
        CenteredTitle("Gas")
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).testTag("gas-list"), verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)) {
            state.error?.let { item("error") { Text(it, color = MaterialTheme.colorScheme.error) } }
            item("current") {
                VerticePanel {
                    CenteredTitle("Cilindro de 45 kg")
                    Text(if (current == null) "Seguimiento sin iniciar" else "Un cilindro en uso")
                    state.installedText?.let { Text("Última instalación: $it") }
                    Button(onClick = { editing = "new" }, enabled = !state.busy) { Text("Registrar cambio de gas") }
                    if (current != null) TextButton(onClick = { editing = current.id }, enabled = !state.busy) { Text("Corregir instalación actual") }
                }
            }
            item("statistics") {
                VerticePanel {
                    CenteredTitle("Duración histórica")
                    Text(state.averageDays?.let { "Promedio: $it días" } ?: "Sin datos suficientes")
                    Text("Ciclos completos utilizados: ${overview?.statistics?.completedCycles ?: 0}")
                    state.estimateText?.let { Text("Próximo cambio estimado: $it") }
                    Text("Estimación estadística de consumo. No mide el nivel real de gas ni garantiza disponibilidad.")
                }
            }
            item("reminder") {
                VerticePanel {
                    CenteredTitle("Recordatorio preventivo")
                    Text(if (state.busy) "Comprobando recordatorio…" else overview?.reminderStatus ?: "Sin datos suficientes")
                    state.reminderDateText?.let { Text("Fecha del aviso: $it") }
                    overview?.data?.settings?.takeIf { it.configured }?.let {
                        Text("${it.advanceDays} días de calendario antes · ${it.time}")
                    }
                    Text("Zona del dispositivo: ${deviceZoneLabel(ZoneId.systemDefault(), Instant.now())}")
                    if (ZoneId.systemDefault().normalized() == ZoneOffset.UTC) {
                        Text("El dispositivo usa GMT/UTC. Si no corresponde, revisa su configuración de fecha y hora.")
                    }
                    TextButton(onClick = onTimeSettings) { Text("Fecha y hora del dispositivo") }
                    TextButton(onClick = { configuring = true }, enabled = !state.busy) { Text("Configurar recordatorio") }
                    overview?.diagnostic?.let { Text(it) }
                    permissions()
                }
            }
            item("history-title") { CenteredTitle("Historial de gas") }
            if (state.history.isEmpty()) item("history-empty") { Text("Todavía no hay ciclos completados.") }
            items(state.history, key = { it.cycle.id }) { row ->
                VerticePanel {
                    Text("Instalación: ${row.installedText}")
                    Text("Cambio siguiente: ${row.endedText}")
                    Text("Duración: ${row.durationDays} días")
                    TextButton(onClick = { editing = row.cycle.id }, enabled = !state.busy,
                        modifier = Modifier.testTag("correct-${row.cycle.id}")) { Text("Corregir fecha de instalación") }
                }
            }
        }
    }
    editing?.let { target ->
        val cycle = overview?.data?.cycles?.find { it.id == target }
        GasDateDialog(target, cycle, state.busy, state.error,
            onSave = { request, date, time -> onSaveDate(target, request, date, time) { editing = null } },
            onDismiss = { editing = null })
    }
    if (configuring && overview != null) GasReminderDialog(overview.data.settings, state.busy, state.error,
        onSave = { days, time -> onConfigure(days, time) { configuring = false } }, onDismiss = { configuring = false })
}

@Composable
private fun GasDateDialog(target: String, cycle: GasCycle?, busy: Boolean, saveError: String?,
    onSave: (String, String, String) -> Unit, onDismiss: () -> Unit) {
    val initial = remember(target) { (cycle?.installedAt ?: Instant.now()).atZone(ZoneId.systemDefault()).toLocalDateTime() }
    val initialTime = initial.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
    var date by rememberSaveable(target) { mutableStateOf(initial.toLocalDate().toString()) }
    var time by rememberSaveable(target) { mutableStateOf(initialTime) }
    val request = rememberSaveable(target) { UUID.randomUUID().toString() }
    var discard by remember { mutableStateOf(false) }
    val close = { if (date != initial.toLocalDate().toString() || time != initialTime) discard = true else onDismiss() }
    AlertDialog(onDismissRequest = { if (!busy) close() },
        title = { CenteredTitle(if (target == "new") "Registrar cambio" else "Corregir instalación") },
        text = { Column {
            OutlinedTextField(date, { date = it }, label = { Text("Fecha (AAAA-MM-DD)") }, enabled = !busy)
            OutlinedTextField(time, { time = it }, label = { Text("Hora (HH:mm:ss)") }, enabled = !busy)
            Text("Zona local: ${ZoneId.systemDefault().id}. Cada cambio real cierra el ciclo anterior.")
            saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { TextButton(onClick = { onSave(request, date, time) }, enabled = !busy) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = close, enabled = !busy) { Text("Cancelar") } })
    if (discard) DiscardGasDialog({ discard = false }, onDismiss)
}

@Composable
private fun GasReminderDialog(initial: GasSettings, busy: Boolean, saveError: String?,
    onSave: (Int?, LocalTime?) -> Unit, onDismiss: () -> Unit) {
    var days by rememberSaveable { mutableStateOf(initial.advanceDays?.toString().orEmpty()) }
    var time by rememberSaveable { mutableStateOf(initial.time?.toString().orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var discard by remember { mutableStateOf(false) }
    val close = {
        if (days != initial.advanceDays?.toString().orEmpty() || time != initial.time?.toString().orEmpty()) discard = true else onDismiss()
    }
    AlertDialog(onDismissRequest = { if (!busy) close() }, title = { CenteredTitle("Aviso preventivo") },
        text = { Column {
            OutlinedTextField(days, { days = it }, label = { Text("Anticipación (días de calendario)") }, enabled = !busy)
            OutlinedTextField(time, { time = it }, label = { Text("Hora (HH:mm)") }, enabled = !busy)
            Text("Se requiere al menos un ciclo completado. El aviso no puede quedar después de la estimación.")
            TextButton(onClick = { onSave(null, null) }, enabled = !busy) { Text("Dejar sin recordatorio") }
            (error ?: saveError)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { TextButton(onClick = {
            try {
                val parsedDays = requireNotNull(days.toIntOrNull()) { "Ingresa la anticipación en días." }
                val parsedTime = LocalTime.parse(time)
                GasRules.validateSettings(initial.copy(advanceDays = parsedDays, time = parsedTime))
                error = null; onSave(parsedDays, parsedTime)
            } catch (_: java.time.format.DateTimeParseException) { error = "Ingresa una hora válida (HH:mm)." }
            catch (invalid: IllegalArgumentException) { error = invalid.message }
        }, enabled = !busy) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = close, enabled = !busy) { Text("Cancelar") } })
    if (discard) DiscardGasDialog({ discard = false }, onDismiss)
}

@Composable
private fun DiscardGasDialog(onKeep: () -> Unit, onDiscard: () -> Unit) {
    AlertDialog(onDismissRequest = onKeep, title = { CenteredTitle("¿Descartar cambios?") },
        text = { Text("Los cambios no se han guardado.") },
        confirmButton = { TextButton(onClick = onDiscard) { Text("Descartar") } },
        dismissButton = { TextButton(onClick = onKeep) { Text("Seguir editando") } })
}
