package com.example.vertice.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeViewModelTest {
    @Test
    fun settingsConfigurationReturnsToSettingsAndThenItsOrigin() {
        val viewModel = HomeViewModel()
        viewModel.navigateTo(VerticeDestination.HISTORY)
        viewModel.openDestination(VerticeDestination.SETTINGS)
        viewModel.openConfiguration(VerticeDestination.SUPPLIERS)
        assertEquals(true, viewModel.uiState.value.configuring)
        viewModel.goBack()
        assertEquals(VerticeDestination.SETTINGS, viewModel.uiState.value.destination)
        assertEquals(false, viewModel.uiState.value.configuring)
        viewModel.goBack()
        assertEquals(VerticeDestination.HISTORY, viewModel.uiState.value.destination)
    }
    @Test
    fun rootNavigationClearsPreviousConfigurationRoute() {
        val viewModel = HomeViewModel()
        viewModel.openDestination(VerticeDestination.SETTINGS)
        viewModel.navigateTo(VerticeDestination.GAS)
        viewModel.goBack()
        assertEquals(VerticeDestination.HOME, viewModel.uiState.value.destination)
    }
    @Test
    fun restoredNavigationIgnoresUnknownDestinations() {
        val viewModel = HomeViewModel()
        viewModel.restoreDestination("SETTINGS")
        viewModel.restoreBackStack(listOf("HISTORY", "unknown"))
        viewModel.goBack()
        assertEquals(VerticeDestination.HISTORY, viewModel.uiState.value.destination)
    }
    @Test
    fun rotationWrapsInBothDirectionsWithoutOpeningSection() {
        val viewModel = HomeViewModel()
        viewModel.rotatePrevious()
        assertEquals(VerticeDestination.GAS, viewModel.uiState.value.selectedSection)
        viewModel.rotateNext()
        assertEquals(VerticeDestination.ORDERS, viewModel.uiState.value.selectedSection)
        repeat(3) { viewModel.rotateNext() }
        assertEquals(VerticeDestination.ORDERS, viewModel.uiState.value.selectedSection)
        assertEquals(VerticeDestination.HOME, viewModel.uiState.value.destination)
    }

    @Test
    fun opensSelectedSectionAndPreservesSelectionOnReturn() {
        val viewModel = HomeViewModel()
        for (section in mainSections) {
            viewModel.selectSection(section)
            viewModel.openSelectedSection()
            assertEquals(section, viewModel.uiState.value.destination)
            viewModel.returnHome()
            assertEquals(section, viewModel.uiState.value.selectedSection)
        }
    }

    @Test
    fun selectingHomeOrCurrentSectionDoesNotRotate() {
        val viewModel = HomeViewModel()
        viewModel.selectSection(VerticeDestination.HOME)
        viewModel.selectSection(VerticeDestination.ORDERS)
        assertEquals(0, viewModel.uiState.value.rotationStep)
    }

    @Test
    fun continuousRotationCommitsSelectionWithoutOpeningSection() {
        val viewModel = HomeViewModel()
        viewModel.settleRotation(4)
        assertEquals(VerticeDestination.HOME, viewModel.uiState.value.destination)
        viewModel.openSelectedSection()
        assertEquals(VerticeDestination.PAYMENTS, viewModel.uiState.value.destination)
    }

    @Test
    fun carouselRestoresSelection() {
        val viewModel = HomeViewModel()
        viewModel.restoreCarousel(-1)
        assertEquals(VerticeDestination.GAS, viewModel.uiState.value.selectedSection)
    }

    @Test
    fun startsAtHome() {
        assertEquals(VerticeDestination.HOME, HomeViewModel().uiState.value.destination)
    }

    @Test
    fun opensEachSectionAndReturnsHome() {
        val viewModel = HomeViewModel()
        for (destination in listOf(VerticeDestination.ORDERS, VerticeDestination.PAYMENTS, VerticeDestination.GAS)) {
            viewModel.navigateTo(destination)
            assertEquals(destination, viewModel.uiState.value.destination)
            viewModel.returnHome()
            assertEquals(VerticeDestination.HOME, viewModel.uiState.value.destination)
        }
    }

    @Test
    fun repeatedSelectionDoesNotPreventReturningHome() {
        val viewModel = HomeViewModel()
        repeat(3) { viewModel.navigateTo(VerticeDestination.ORDERS) }
        viewModel.returnHome()
        assertEquals(VerticeDestination.HOME, viewModel.uiState.value.destination)
    }

    @Test
    fun restoresEachSavedDestination() {
        for (destination in VerticeDestination.entries) {
            val viewModel = HomeViewModel()
            viewModel.restoreDestination(destination.name)
            assertEquals(destination, viewModel.uiState.value.destination)
        }
    }

    @Test
    fun invalidSavedDestinationFallsBackToHome() {
        val viewModel = HomeViewModel()
        for (name in listOf(null, "unknown", "")) {
            viewModel.navigateTo(VerticeDestination.GAS)
            viewModel.restoreDestination(name)
            assertEquals(VerticeDestination.HOME, viewModel.uiState.value.destination)
        }
    }
}
