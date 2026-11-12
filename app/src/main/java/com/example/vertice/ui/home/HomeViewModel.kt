package com.example.vertice.ui.home

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VerticeDestination(val title: String) {
    HOME("Inicio"), ORDERS("Pedidos"), PAYMENTS("Pagos"), GAS("Gas"),
    SUPPLIERS("Proveedores"), HISTORY("Historial"), SETTINGS("Ajustes")
}

val mainSections = listOf(VerticeDestination.ORDERS, VerticeDestination.PAYMENTS, VerticeDestination.GAS)

data class HomeUiState(
    val destination: VerticeDestination = VerticeDestination.HOME,
    val rotationStep: Int = 0,
    val backStack: List<VerticeDestination> = emptyList(),
    val configuring: Boolean = false
) {
    val selectedSection: VerticeDestination
        get() = mainSections[Math.floorMod(rotationStep, mainSections.size)]
}

class HomeViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(HomeUiState())
    val uiState = mutableState.asStateFlow()

    fun navigateTo(destination: VerticeDestination) {
        mutableState.value = mutableState.value.copy(destination = destination, backStack = emptyList(), configuring = false)
    }
    fun openDestination(destination: VerticeDestination) {
        val current = mutableState.value
        if (current.destination != destination) mutableState.value = current.copy(destination = destination, configuring = false,
            backStack = current.backStack + current.destination)
    }
    fun goBack() {
        val current = mutableState.value
        mutableState.value = current.copy(destination = current.backStack.lastOrNull() ?: VerticeDestination.HOME, configuring = false,
            backStack = current.backStack.dropLast(1))
    }
    fun restoreBackStack(names: List<String>) {
        mutableState.value = mutableState.value.copy(backStack = names.mapNotNull { name -> VerticeDestination.entries.find { it.name == name } })
    }
    fun openConfiguration(destination: VerticeDestination) {
        openDestination(destination)
        mutableState.value = mutableState.value.copy(configuring = true)
    }
    fun restoreConfiguration(enabled: Boolean) { mutableState.value = mutableState.value.copy(configuring = enabled) }

    fun returnHome() = navigateTo(VerticeDestination.HOME)

    fun rotateNext() {
        mutableState.value = mutableState.value.copy(rotationStep = mutableState.value.rotationStep + 1)
    }

    fun rotatePrevious() {
        mutableState.value = mutableState.value.copy(rotationStep = mutableState.value.rotationStep - 1)
    }

    fun selectSection(section: VerticeDestination) {
        val target = mainSections.indexOf(section)
        if (target < 0) return
        val current = mainSections.indexOf(mutableState.value.selectedSection)
        val delta = Math.floorMod(target - current, mainSections.size)
        when (delta) {
            1 -> rotateNext()
            2 -> rotatePrevious()
        }
    }

    fun openSelectedSection() = navigateTo(mutableState.value.selectedSection)

    fun settleRotation(step: Int) {
        mutableState.value = mutableState.value.copy(rotationStep = step)
    }

    fun restoreCarousel(step: Int) {
        mutableState.value = mutableState.value.copy(
            rotationStep = Math.floorMod(step, mainSections.size)
        )
    }

    fun restoreDestination(name: String?) {
        val destination = VerticeDestination.entries.firstOrNull { it.name == name }
        mutableState.value = mutableState.value.copy(destination = destination ?: VerticeDestination.HOME)
    }
}
