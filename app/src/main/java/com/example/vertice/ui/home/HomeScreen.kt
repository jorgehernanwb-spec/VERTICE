package com.example.vertice.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.res.painterResource
import com.example.vertice.R
import androidx.compose.ui.semantics.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vertice.ui.components.CenteredTitle
import com.example.vertice.ui.theme.VERTICETheme

@Composable
fun VerticeApp(
    state: HomeUiState,
    onReturnHome: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelect: (VerticeDestination) -> Unit,
    onOpen: () -> Unit,
    onSettleRotation: (Int) -> Unit,
    ordersContent: (@Composable () -> Unit)? = null,
    paymentsContent: (@Composable () -> Unit)? = null,
    gasContent: (@Composable () -> Unit)? = null,
    suppliersContent: (@Composable () -> Unit)? = null,
    historyContent: (@Composable () -> Unit)? = null,
    settingsContent: (@Composable () -> Unit)? = null,
    onNavigate: (VerticeDestination) -> Unit = {},
    onSettings: () -> Unit = { onNavigate(VerticeDestination.SETTINGS) },
    onBack: () -> Unit = onReturnHome
) {
    BackHandler(enabled = state.destination != VerticeDestination.HOME, onBack = onBack)
    val sectionContent = when (state.destination) {
        VerticeDestination.ORDERS -> ordersContent
        VerticeDestination.PAYMENTS -> paymentsContent
        VerticeDestination.GAS -> gasContent
        VerticeDestination.SUPPLIERS -> suppliersContent
        VerticeDestination.HISTORY -> historyContent
        VerticeDestination.SETTINGS -> settingsContent
        else -> null
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            val destinations = listOf(VerticeDestination.HOME, VerticeDestination.SUPPLIERS,
                VerticeDestination.PAYMENTS, VerticeDestination.HISTORY, VerticeDestination.GAS)
            destinations.forEachIndexed { index, destination ->
                val active = state.destination == destination || (destination == VerticeDestination.SUPPLIERS && state.destination == VerticeDestination.ORDERS)
                NavigationBarItem(selected = active, onClick = { onNavigate(destination) },
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "Ir a ${destination.title}"
                        selected = active; role = Role.Tab
                        onClick { onNavigate(destination); true }
                    }, colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.primary),
                    icon = { Icon(painterResource(listOf(R.drawable.ic_nav_home, R.drawable.ic_nav_suppliers,
                        R.drawable.ic_nav_payments, R.drawable.ic_nav_history, R.drawable.ic_nav_gas)[index]), contentDescription = null) },
                    label = { Text(destination.title) })
            }
        }
    }) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
            if (sectionContent != null) {
                Column(Modifier.widthIn(max = 600.dp).fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    BrandHeader(onSettings)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.weight(1f)) { sectionContent() }
                }
            } else {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BrandHeader(onSettings)
                if (state.destination == VerticeDestination.HOME) {
                    HomeScreen(state, onPrevious, onNext, onSelect, onOpen, onSettleRotation)
                } else {
                    SectionScreen(state.destination, onReturnHome)
                }
            }
            }
        }
    }
}

@Composable
private fun BrandHeader(onSettings: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(48.dp))
            Text("VÉRTICE", modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Light,
                letterSpacing = 4.sp, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
            IconButton(onClick = onSettings, modifier = Modifier.semantics { contentDescription = "Ajustes" }) {
                Icon(painterResource(R.drawable.ic_nav_settings), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Text("PEDIDOS Y NOTIFICACIONES", modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelMedium, letterSpacing = 2.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelect: (VerticeDestination) -> Unit,
    onOpen: () -> Unit,
    onSettleRotation: (Int) -> Unit
) {
    CenteredTitle("Inicio")
    Text(
        "Todo a su tiempo.", style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
    )
    OrbitalCarousel(state, onPrevious, onNext, onSelect, onOpen, onSettleRotation)
}

@Composable
private fun SectionScreen(destination: VerticeDestination, onReturnHome: () -> Unit) {
    CenteredTitle(destination.title)
    Text(
        when (destination) {
            VerticeDestination.ORDERS -> "Aquí podrás consultar tus pedidos a proveedores."
            VerticeDestination.PAYMENTS -> "Aquí podrás consultar tus pagos recurrentes."
            VerticeDestination.GAS -> "Aquí podrás consultar los cambios de tu cilindro de 45 kg."
            VerticeDestination.HOME -> ""
            else -> ""
        },
        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge
    )
    OutlinedButton(onClick = onReturnHome) { Text("Volver al inicio") }
}

@Preview(showBackground = true)
@Composable
private fun HomePreview() {
    VERTICETheme { VerticeApp(HomeUiState(), {}, {}, {}, {}, {}, {}) }
}
