package com.example.vertice.ui.payments

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.vertice.domain.model.PaymentService
import com.example.vertice.domain.usecase.PaymentCalendar
import com.example.vertice.ui.components.*
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter

@Composable
fun PaymentsRoute(viewModel: PaymentsViewModel, onHistory: () -> Unit = {}, onOpenSettings: () -> Unit = {}, configureOnOpen: Boolean = false) {
    val state by viewModel.uiState.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refresh() }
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
    PaymentsScreen(state, viewModel::markPaid, viewModel::configure, onHistory = onHistory, onOpenSettings = onOpenSettings,
        configureOnOpen = configureOnOpen, onPermissions = {
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
    }, onAlarms = {
        if (Build.VERSION.SDK_INT >= 31) try {
            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()))
        } catch (_: android.content.ActivityNotFoundException) { viewModel.showError("Revisa Alarmas y recordatorios en Android.") }
    }, onSettings = {
        try {
            val intent = if (Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
            context.startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) { viewModel.showError("Revisa las notificaciones de VÉRTICE en Android.") }
    })
}

@Composable
fun PaymentsScreen(state: PaymentsUiState, onPaid: (String) -> Unit,
    onConfigure: (String, LocalTime?, Int?, () -> Unit) -> Unit,
    onPermissions: () -> Unit = {}, onAlarms: () -> Unit = {}, onSettings: () -> Unit = {}, onHistory: () -> Unit = {},
    onOpenSettings: (() -> Unit)? = null, configureOnOpen: Boolean = false) {
    var choosingService by rememberSaveable(configureOnOpen) { mutableStateOf(configureOnOpen) }
    var editing by remember { mutableStateOf<PaymentService?>(null) }
    var confirming by remember { mutableStateOf<PaymentCardState?>(null) }
    Column(Modifier.fillMaxSize()) {
        CenteredTitle("Pagos")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Text("Servicios", modifier = Modifier.padding(12.dp))
            TextButton(onClick = onHistory) { Text("Historial") }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.weight(1f).testTag("payments-list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            state.error?.let { item("error") { Text(it, color = MaterialTheme.colorScheme.error) } }
            run {
                items(state.cards, key = { it.service.id }) { card ->
                    var details by rememberSaveable(card.service.id) { mutableStateOf(false) }
                    VerticePanel(highlighted = card.urgency != null) {
                        CenteredTitle(card.service.name)
                        Text("Mes actual: ${card.period}")
                        Text(if (card.payment?.paid == true) "Pagado" else "Pendiente", color = MaterialTheme.colorScheme.primary)
                        Text("Ventana mensual: días ${card.service.startDay}–${card.service.endDay}")
                        Text(card.windowMessage)
                        card.urgency?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
                        Text(when {
                            state.busy -> "Actualizando avisos…"
                            !card.service.configured -> "Horario por configurar"
                            state.diagnostic != null -> "Avisos bloqueados · revisa Ajustes"
                            else -> "Horario configurado"
                        })
                        TextButton(onClick = { editing = card.service }, enabled = !state.busy) { Text("Configurar ${card.service.name}") }
                        if (card.canPay) Button(onClick = { confirming = card }, enabled = !state.busy,
                            modifier = Modifier.testTag("pay-${card.service.id}")) { Text("Pagado") }
                        TextButton(onClick = { details = !details }, modifier = Modifier.testTag("payment-details-${card.service.id}")) {
                            Text(if (details) "Ocultar detalles" else "Más información")
                        }
                        if (details) {
                            Text(card.configuration)
                            if (card.service.id == "toteat") Text("Riesgo de corte del sistema el día 14, informado por el usuario. No es un vencimiento contractual verificado.")
                            if (card.service.id == "internet") Text("El día 15 no es una fecha de vencimiento contractual confirmada.")
                        }
                    }
                }
                item("permissions") {
                    Column {
                        state.diagnostic?.let { Text(it) }
                        if (onOpenSettings != null) TextButton(onClick = onOpenSettings) { Text("Revisar permisos en Ajustes") }
                        else {
                        TextButton(onClick = onPermissions) { Text("Permitir notificaciones") }
                        TextButton(onClick = onSettings) { Text("Ajustes de notificaciones") }
                        if (Build.VERSION.SDK_INT >= 31) TextButton(onClick = onAlarms) { Text("Permitir alarmas exactas") }
                        }
                    }
                }
            }
        }
    }
    if (choosingService) AlertDialog(onDismissRequest = { choosingService = false },
        title = { CenteredTitle("Horarios de Pagos") },
        text = { Column {
            if (state.busy) Text("Cargando servicios…")
            state.data.services.forEach { service ->
                TextButton(enabled = !state.busy, onClick = { editing = service; choosingService = false }) { Text("Configurar ${service.name}") }
            }
        } }, confirmButton = { TextButton(onClick = { choosingService = false }) { Text("Cerrar") } })
    confirming?.let { card ->
        AlertDialog(onDismissRequest = { confirming = null }, title = { CenteredTitle("Confirmar pago") },
            text = { Text("${card.service.name} · ${card.period}. Registrarás este mes como pagado; no se realiza ningún pago bancario.") },
            confirmButton = { TextButton(onClick = { card.payment?.let { onPaid(it.id) }; confirming = null }) { Text("Confirmar pagado") } },
            dismissButton = { TextButton(onClick = { confirming = null }) { Text("Cancelar") } })
    }
    editing?.let { service ->
        PaymentConfiguration(service, state.busy, state.error,
            onSave = { time, frequency -> onConfigure(service.id, time, frequency) { editing = null } },
            onDismiss = { editing = null })
    }
}

@Composable
private fun PaymentConfiguration(service: PaymentService, busy: Boolean, saveError: String?,
    onSave: (LocalTime?, Int?) -> Unit, onDismiss: () -> Unit) {
    var time by rememberSaveable(service.id) { mutableStateOf(service.time?.toString().orEmpty()) }
    var frequency by rememberSaveable(service.id) { mutableStateOf(service.frequencyDays?.toString().orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var discard by remember { mutableStateOf(false) }
    val close = {
        if (time != service.time?.toString().orEmpty() || frequency != service.frequencyDays?.toString().orEmpty())
            discard = true else onDismiss()
    }
    AlertDialog(onDismissRequest = { if (!busy) close() }, title = { CenteredTitle("Configurar ${service.name}") },
        text = { Column {
            OutlinedTextField(time, { time = it }, label = { Text("Hora (HH:mm)") }, enabled = !busy)
            OutlinedTextField(frequency, { frequency = it }, label = { Text("Cada cuántos días") }, enabled = !busy)
            Text("Desde el día ${service.startDay}, repite cada N días hasta el ${service.endDay}, inclusive. No habrá avisos fuera de esta ventana.")
            TextButton(onClick = { onSave(null, null) }, enabled = !busy) { Text("Dejar horario sin configurar") }
            (error ?: saveError)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            try {
                val parsed = LocalTime.parse(time)
                val every = requireNotNull(frequency.toIntOrNull()) { "Ingresa una frecuencia en días." }
                PaymentCalendar().validate(service.copy(time = parsed, frequencyDays = every))
                error = null; onSave(parsed, every)
            } catch (_: java.time.format.DateTimeParseException) { error = "Ingresa una hora válida (HH:mm)." }
            catch (invalid: IllegalArgumentException) { error = invalid.message }
        }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = close, enabled = !busy) { Text("Cancelar") } })
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { CenteredTitle("¿Descartar cambios?") },
        text = { Text("El horario no se ha guardado.") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Descartar") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Seguir editando") } })
}
