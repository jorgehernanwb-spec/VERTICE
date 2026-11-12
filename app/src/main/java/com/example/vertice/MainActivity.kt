package com.example.vertice

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModel
import android.content.Intent
import com.example.vertice.app.VerticeApplication
import com.example.vertice.ui.orders.OrdersViewModel
import com.example.vertice.ui.orders.OrdersRoute
import com.example.vertice.ui.payments.PaymentsViewModel
import com.example.vertice.ui.payments.PaymentsRoute
import com.example.vertice.ui.gas.GasViewModel
import com.example.vertice.ui.gas.GasRoute
import com.example.vertice.ui.history.HistoryViewModel
import com.example.vertice.ui.history.HistoryRoute
import com.example.vertice.ui.settings.SettingsViewModel
import com.example.vertice.ui.settings.SettingsRoute
import com.example.vertice.domain.model.RecordCategory
import com.example.vertice.ui.home.VerticeDestination
import com.example.vertice.ui.home.HomeViewModel
import com.example.vertice.ui.home.VerticeApp
import com.example.vertice.ui.theme.VERTICETheme

class MainActivity : ComponentActivity() {
    private lateinit var homeViewModel: HomeViewModel
    private lateinit var ordersViewModel: OrdersViewModel
    private lateinit var paymentsViewModel: PaymentsViewModel
    private lateinit var gasViewModel: GasViewModel
    private lateinit var historyViewModel: HistoryViewModel
    private lateinit var settingsViewModel: SettingsViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        homeViewModel = ViewModelProvider(this)[HomeViewModel::class.java]
        val graph = (application as VerticeApplication).graph
        ordersViewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = OrdersViewModel(graph.orders) as T
        })[OrdersViewModel::class.java]
        paymentsViewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = PaymentsViewModel(graph.payments) as T
        })[PaymentsViewModel::class.java]
        gasViewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = GasViewModel(graph.gas) as T
        })[GasViewModel::class.java]
        historyViewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = HistoryViewModel(graph.history) as T
        })[HistoryViewModel::class.java]
        settingsViewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(graph.settings, graph::refreshAll) as T
        })[SettingsViewModel::class.java]
        if (savedInstanceState != null) {
            homeViewModel.restoreDestination(savedInstanceState.getString(DESTINATION_KEY))
            homeViewModel.restoreBackStack(savedInstanceState.getStringArrayList("vertice.backStack").orEmpty())
            homeViewModel.restoreConfiguration(savedInstanceState.getBoolean("vertice.configuring"))
            homeViewModel.restoreCarousel(
                savedInstanceState.getInt("vertice.rotation")
            )
        }
        if (intent.getBooleanExtra("open_orders", false)) {
            homeViewModel.navigateTo(VerticeDestination.ORDERS)
            intent.removeExtra("open_orders")
        }
        ordersViewModel.refresh()
        paymentsViewModel.refresh()
        gasViewModel.refresh()
        if (intent.getBooleanExtra("open_gas", false)) {
            homeViewModel.navigateTo(VerticeDestination.GAS)
            intent.removeExtra("open_gas")
        }
        if (intent.getBooleanExtra("open_payments", false)) {
            homeViewModel.navigateTo(VerticeDestination.PAYMENTS)
            intent.removeExtra("open_payments")
        }
        setContent {
            val state by homeViewModel.uiState.collectAsState()
            VERTICETheme {
                VerticeApp(
                    state, homeViewModel::returnHome, homeViewModel::rotatePrevious,
                    homeViewModel::rotateNext, homeViewModel::selectSection,
                    homeViewModel::openSelectedSection, homeViewModel::settleRotation,
                    ordersContent = { OrdersRoute(ordersViewModel, onHistory = { openHistory(RecordCategory.ORDERS) },
                        onSettings = { homeViewModel.openDestination(VerticeDestination.SETTINGS) }) },
                    paymentsContent = { PaymentsRoute(paymentsViewModel, onHistory = { openHistory(RecordCategory.PAYMENTS) },
                        onOpenSettings = { homeViewModel.openDestination(VerticeDestination.SETTINGS) }, configureOnOpen = state.configuring) },
                    gasContent = { GasRoute(gasViewModel, onSettings = { homeViewModel.openDestination(VerticeDestination.SETTINGS) }, configureOnOpen = state.configuring) },
                    suppliersContent = { OrdersRoute(ordersViewModel, initialTab = 1, onHistory = { openHistory(RecordCategory.ORDERS) },
                        onSettings = { homeViewModel.openDestination(VerticeDestination.SETTINGS) }) },
                    historyContent = { HistoryRoute(historyViewModel) },
                    settingsContent = { SettingsRoute(settingsViewModel) { category ->
                        homeViewModel.openConfiguration(when (category) {
                            RecordCategory.ORDERS -> VerticeDestination.SUPPLIERS
                            RecordCategory.PAYMENTS -> VerticeDestination.PAYMENTS
                            RecordCategory.GAS -> VerticeDestination.GAS
                        })
                    } },
                    onNavigate = { destination ->
                        if (destination == VerticeDestination.HISTORY) historyViewModel.category(null)
                        homeViewModel.navigateTo(destination)
                    },
                    onSettings = { homeViewModel.openDestination(VerticeDestination.SETTINGS) },
                    onBack = homeViewModel::goBack
                )
            }
        }
    }
    private fun openHistory(category: RecordCategory) {
        historyViewModel.category(category)
        homeViewModel.openDestination(VerticeDestination.HISTORY)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("open_gas", false)) {
            homeViewModel.navigateTo(VerticeDestination.GAS)
            intent.removeExtra("open_gas")
        }
        if (intent.getBooleanExtra("open_payments", false)) {
            homeViewModel.navigateTo(VerticeDestination.PAYMENTS)
            intent.removeExtra("open_payments")
        }
        if (intent.getBooleanExtra("open_orders", false)) {
            homeViewModel.navigateTo(VerticeDestination.ORDERS)
            intent.removeExtra("open_orders")
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(DESTINATION_KEY, homeViewModel.uiState.value.destination.name)
        outState.putStringArrayList("vertice.backStack", ArrayList(homeViewModel.uiState.value.backStack.map { it.name }))
        outState.putBoolean("vertice.configuring", homeViewModel.uiState.value.configuring)
        outState.putInt("vertice.rotation", homeViewModel.uiState.value.rotationStep)
        super.onSaveInstanceState(outState)
    }

    private companion object {
        const val DESTINATION_KEY = "vertice.destination"
    }
}
