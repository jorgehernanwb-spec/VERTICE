package com.example.vertice.ui.orders

import android.Manifest
import android.content.Intent
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.OrderCalendar
import com.example.vertice.ui.components.CenteredTitle
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun OrdersRoute(viewModel: OrdersViewModel, initialTab: Int = 0, onHistory: () -> Unit = {}, onSettings: () -> Unit = {}) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refresh() }
    LaunchedEffect(lifecycle, viewModel) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(60_000)
                viewModel.refresh()
            }
        }
    }
    DisposableEffect(lifecycle, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycle.addObserver(observer)
        viewModel.refresh()
        onDispose { lifecycle.removeObserver(observer) }
    }
    OrdersScreen(state, viewModel::save, viewModel::deactivate, viewModel::resolve,
        viewModel::clearError, onHistory = onHistory, initialTab = initialTab, onOpenSettings = onSettings, onNotifications = {
            if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else if (Build.VERSION.SDK_INT >= 26) context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            else context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:${context.packageName}".toUri()))
        }, onAlarms = {
            if (Build.VERSION.SDK_INT >= 31) {
                try { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    "package:${context.packageName}".toUri())) }
                catch (_: android.content.ActivityNotFoundException) { viewModel.showError("Abre Alarmas y recordatorios en los ajustes de Android.") }
            }
        }, onNotificationSettings = {
            try {
                if (Build.VERSION.SDK_INT >= 26) context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                else context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    "package:${context.packageName}".toUri()))
            }
            catch (_: android.content.ActivityNotFoundException) { viewModel.showError("Abre las notificaciones de VÉRTICE en los ajustes de Android.") }
        })
}

@Composable
fun OrdersScreen(
    state: OrdersUiState,
    onSave: (Supplier, () -> Unit) -> Unit,
    onDeactivate: (String) -> Unit,
    onResolve: (String, OrderStatus) -> Unit,
    onClearError: () -> Unit,
    onNotifications: () -> Unit,
    onAlarms: () -> Unit,
    onNotificationSettings: () -> Unit,
    onHistory: () -> Unit = {},
    initialTab: Int = 0,
    onOpenSettings: (() -> Unit)? = null
) {
    var tab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab) }
    var editing by remember { mutableStateOf<Supplier?>(null) }
    var deactivating by remember { mutableStateOf<Supplier?>(null) }


    var diagnosticsExpanded by rememberSaveable { mutableStateOf(false) }
    val catalog = state.catalog
    Column(Modifier.fillMaxSize()) {
        CenteredTitle("Pedidos")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("Proveedores", "Administrar", "Historial").forEachIndexed { index, title ->
                TextButton(onClick = { if (index == 2) onHistory() else tab = index }, modifier = Modifier.semantics {
                    selected = tab == index
                    role = Role.Tab
                }) { Text(title) }
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("orders-list"),
            state = key(tab) { rememberLazyListState() },
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item("summary") {
                Text("${catalog.size} proveedores activos",
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.error?.let { message ->
                item("error") {
                    OrderPanel {
                        Text(message, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onClearError) { Text("Cerrar mensaje") }
                    }
                }
            }
            item("diagnostic-toggle") {
                if (!state.busy && state.diagnostic != null) Text(state.diagnostic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { if (onOpenSettings != null) onOpenSettings() else diagnosticsExpanded = !diagnosticsExpanded },
                    modifier = Modifier.fillMaxWidth().semantics {
                        stateDescription = if (diagnosticsExpanded) "Expandido" else "Contraído"
                    }) { Text(if (state.diagnostic != null) "Revisar recordatorios: atención necesaria" else "Ver configuración de recordatorios") }
            }
            if (diagnosticsExpanded) item("diagnostic") {
                OrderPanel {
                    CenteredTitle("Recordatorios · ${state.zone}")
                    Text(if (state.busy) "Comprobando recordatorios…" else state.diagnostic
                        ?: if (state.error != null) "No se pudo verificar la programación."
                        else "Permisos disponibles. Los avisos futuros se concilian con Android.")
                    TextButton(onClick = onNotifications) { Text("Permitir notificaciones") }
                    TextButton(onClick = onNotificationSettings) { Text("Ajustes de notificaciones") }
                    if (Build.VERSION.SDK_INT >= 31) TextButton(onClick = onAlarms) { Text("Permitir alarmas exactas") }
                }
            }
            when (tab) {
                0 -> {
                    item("catalog-title") { CenteredTitle("Proveedores activos") }
                    if (catalog.isEmpty() && !state.busy) item("catalog-empty") {
                        Text("No hay proveedores activos. Puedes agregarlos desde Administrar.")
                    }
                    items(catalog, key = { "supplier:${it.supplier.id}" }) { card ->
                        SupplierCatalogCard(card, state, onResolve)
                    }
                }
                1 -> {
                    item("suppliers-title") {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            CenteredTitle("Proveedores")
                            Button(onClick = { editing = Supplier(UUID.randomUUID().toString(), "", emptySet()) }, enabled = !state.busy) {
                                Text("Agregar proveedor")
                            }
                        }
                    }
                    items(state.data.suppliers, key = { "supplier:${it.id}" }) { supplier ->
                        OrderPanel {
                            CenteredTitle(supplier.name)
                            Text(if (supplier.active) "Activo" else "Desactivado")
                            Text("Reparto: ${deliveryDaysLabel(supplier.deliveryDays)}")
                            Text("Pedido: ${supplier.deliveryDays.sortedBy { it.value }.joinToString { dayLabel(it.minus(1)) }}")
                            Text("Primer aviso: ${supplier.notificationTime}")
                            TextButton(onClick = { editing = supplier }, enabled = !state.busy) { Text("Editar ${supplier.name}") }
                            if (supplier.active) TextButton(onClick = { deactivating = supplier }, enabled = !state.busy) {
                                Text("Desactivar ${supplier.name}")
                            }
                        }
                    }
                }
            }
        }
    }
    deactivating?.let { supplier ->
        AlertDialog(onDismissRequest = { deactivating = null }, title = { CenteredTitle("Desactivar proveedor") },
            text = { Text("Se cancelarán los avisos futuros de ${supplier.name}. El historial se conserva.") },
            confirmButton = { TextButton(onClick = { onDeactivate(supplier.id); deactivating = null }) { Text("Desactivar") } },
            dismissButton = { TextButton(onClick = { deactivating = null }) { Text("Cancelar") } })
    }
    editing?.let { supplier ->
        SupplierEditor(supplier, state.busy, state.error,
            onSave = { onSave(it) { editing = null } }, onDismiss = { editing = null })
    }
}

@Composable
private fun SupplierCatalogCard(card: SupplierCardState, state: OrdersUiState, onResolve: (String, OrderStatus) -> Unit) {
    val order = card.activeOrder
    OrderPanel(highlighted = order != null) {
        CenteredTitle(card.name)
        Text("Días de reparto", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(deliveryDaysLabel(card.supplier.deliveryDays), style = MaterialTheme.typography.titleMedium)
        Text(when {
            state.busy -> "Actualizando avisos…"
            state.error != null || state.verificationFailed -> "Estado de avisos sin verificar"
            state.diagnostic != null -> "Avisos no disponibles · revisa Ajustes"
            else -> "Recordatorios habilitados"
        }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (order != null) {
            Text("Pedido activo · reparto ${order.deliveryDate}", color = MaterialTheme.colorScheme.primary)
            Text("Pendiente de respuesta")
            Button(onClick = { onResolve(order.id, OrderStatus.DONE) }, enabled = !state.busy,
                modifier = Modifier.semantics { contentDescription = "Pedido realizado: ${card.name}" }) {
                Text("Pedido realizado")
            }
            OutlinedButton(onClick = { onResolve(order.id, OrderStatus.NOT_NEEDED) }, enabled = !state.busy,
                modifier = Modifier.semantics { contentDescription = "No necesito pedir: ${card.name}" }) {
                Text("No necesito pedir")
            }
        }
    }
}

@Composable
private fun SupplierEditor(initial: Supplier, busy: Boolean, saveError: String?, onSave: (Supplier) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable(initial.id) { mutableStateOf(initial.name) }
    var days by rememberSaveable(initial.id) { mutableStateOf(initial.deliveryDays.map { it.value }) }
    var time by rememberSaveable(initial.id) { mutableStateOf(initial.notificationTime.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    var discard by remember { mutableStateOf(false) }
    val close = {
        if (name != initial.name || days.toSet() != initial.deliveryDays.map { it.value }.toSet() ||
            time != initial.notificationTime.toString()) discard = true else onDismiss()
    }
    BackHandler(onBack = close)
    AlertDialog(onDismissRequest = { if (!busy) close() },
        title = { CenteredTitle(if (initial.name.isBlank()) "Agregar proveedor" else "Editar proveedor") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, enabled = !busy)
                Text("Días de reparto")
                DayOfWeek.entries.forEach { day ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(day.value in days, { checked ->
                            days = if (checked) days + day.value else days - day.value
                        }, enabled = !busy)
                        Text(dayLabel(day))
                    }
                }
                OutlinedTextField(time, { time = it }, label = { Text("Primer aviso (HH:mm)") },
                    supportingText = { Text("El pedido se realiza el día anterior al reparto.") }, enabled = !busy)
                val parsedTime = runCatching { LocalTime.parse(time) }.getOrNull()
                if (parsedTime != null) {
                    val previewDate = LocalDate.of(2026, 11, 17)
                    val calendar = OrderCalendar()
                    Text("Avisos: " + calendar.reminderTimes(previewDate, parsedTime).joinToString { instant ->
                        val local = instant.atZone(calendar.zone)
                        "${local.toLocalTime()} (${if (local.toLocalDate() == previewDate) "día de reparto" else "día de pedido"})"
                    })
                }
                (error ?: saveError)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            try {
                val supplier = initial.copy(name = name.trim(), deliveryDays = days.map(DayOfWeek::of).toSet(),
                    notificationTime = LocalTime.parse(time))
                OrderCalendar().validate(supplier)
                error = null
                onSave(supplier)
            } catch (_: java.time.format.DateTimeParseException) { error = "Ingresa una hora válida en formato HH:mm." }
            catch (invalid: IllegalArgumentException) { error = invalid.message ?: "Revisa los datos." }
        }) { Text("Guardar") } },
        dismissButton = { TextButton(enabled = !busy, onClick = close) { Text("Cancelar") } })
    if (discard) AlertDialog(onDismissRequest = { discard = false },
        title = { CenteredTitle("¿Descartar cambios?") },
        text = { Text("Los cambios del formulario no se han guardado.") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Descartar") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Seguir editando") } })
}

@Composable
private fun OrderPanel(highlighted: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), border = if (highlighted)
        androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
        Column(Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

private fun dayLabel(day: DayOfWeek): String = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")[day.value - 1]
