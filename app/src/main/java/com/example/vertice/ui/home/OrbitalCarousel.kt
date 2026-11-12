package com.example.vertice.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.vertice.ui.components.SectionCard
import kotlin.math.cos
import kotlin.math.sin

internal val OrbitRotationKey = SemanticsPropertyKey<Float>("OrbitRotation")

@Composable
fun OrbitalCarousel(
    state: HomeUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelect: (VerticeDestination) -> Unit,
    onOpen: () -> Unit,
    onSettleRotation: (Int) -> Unit,
    animationsDisabled: Boolean = rememberSystemAnimationsDisabled()
) {
    val selected = state.selectedSection
    var menu by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val simple = animationsDisabled || density.fontScale >= 1.5f || maxWidth < 220.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (simple) {
            SectionCard(selected.title, sectionDescription(selected), highlighted = true,
                modifier = Modifier.testTag("central-card").semantics {
                    contentDescription = "Abrir ${selected.title}"
                }, onClick = onOpen)
        } else {
            Orbit(state, onSettleRotation, onSelect, onOpen)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = onPrevious,
                modifier = Modifier.semantics { contentDescription = "Sección anterior" }) {
                Text("‹", style = MaterialTheme.typography.headlineSmall)
            }
            Box {
                TextButton(onClick = { menu = true }, modifier = Modifier.semantics {
                    contentDescription = "Elegir sección"
                    stateDescription = "${selected.title}, seleccionada"
                    liveRegion = LiveRegionMode.Polite
                }) { Text("${selected.title} · ${mainSections.indexOf(selected) + 1}/3 ▾") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    mainSections.forEach { section ->
                        DropdownMenuItem(text = { Text(section.title) },
                            modifier = Modifier.semantics { contentDescription = "Seleccionar ${section.title}" },
                            onClick = { onSelect(section); menu = false })
                    }
                }
            }
            OutlinedButton(onClick = onNext,
                modifier = Modifier.semantics { contentDescription = "Sección siguiente" }) {
                Text("›", style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
    }
}

@Composable
private fun Orbit(
    state: HomeUiState,
    onSettleRotation: (Int) -> Unit,
    onSelect: (VerticeDestination) -> Unit,
    onOpen: () -> Unit
) {
    val density = LocalDensity.current
    val animated = remember { Animatable(state.rotationStep * ORBIT_STEP_DEGREES) }
    var dragging by remember { mutableStateOf(false) }
    var dragRotation by remember { mutableFloatStateOf(animated.value) }
    val currentSettle by rememberUpdatedState(onSettleRotation)
    LaunchedEffect(state.rotationStep, dragging) {
        if (!dragging) animated.animateTo(state.rotationStep * ORBIT_STEP_DEGREES,
            spring(dampingRatio = 1f, stiffness = 260f))
    }
    val rotation = if (dragging) dragRotation else animated.value
    val gold = MaterialTheme.colorScheme.primary
    val cardHeight = 180.dp * density.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val orbitWidth = maxWidth
        val pixelsPerStep = with(density) { (orbitWidth * .85f).toPx() }
        Box(Modifier.fillMaxWidth().height(cardHeight + 128.dp).testTag("orbit")
            .semantics { this[OrbitRotationKey] = rotation }
            .draggable(orientation = Orientation.Horizontal, startDragImmediately = animated.isRunning,
                state = rememberDraggableState { delta ->
                    dragRotation = draggedOrbitRotation(dragRotation, delta, pixelsPerStep)
                },
                onDragStarted = {
                    animated.stop()
                    dragRotation = animated.value
                    dragging = true
                },
                onDragStopped = { velocity ->
                    animated.snapTo(dragRotation)
                    currentSettle(settledOrbitStep(dragRotation, velocity, pixelsPerStep))
                    dragging = false
                }), contentAlignment = Alignment.Center) {
        val radius = with(density) { (orbitWidth * .34f).toPx() }
        Canvas(Modifier.fillMaxSize()) {
            drawOval(gold.copy(alpha = .16f),
                topLeft = Offset(size.width * .04f, size.height * .68f),
                size = Size(size.width * .92f, size.height * .18f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }
        mainSections.forEachIndexed { index, section ->
            val angle = Math.toRadians((index * 120f - rotation).toDouble())
            val depth = cos(angle).toFloat()
            val side = sin(angle).toFloat()
            val front = (depth + 1f) / 2f
            val isSelected = section == state.selectedSection
            SectionCard(
                title = section.title,
                description = sectionDescription(section),
                highlighted = isSelected,
                modifier = Modifier.width(orbitWidth * .52f).heightIn(min = cardHeight)
                    .zIndex(depth).graphicsLayer {
                        translationX = side * radius
                        translationY = -(1f - depth) * 54.dp.toPx()
                        scaleX = .46f + .54f * front
                        scaleY = .46f + .54f * front
                        rotationY = -side * 22f
                        cameraDistance = 12f * density.density
                        alpha = .90f + .10f * front
                        shadowElevation = if (isSelected) 16.dp.toPx() else 2.dp.toPx()
                    }.then(if (isSelected) Modifier.testTag("central-card").semantics {
                        contentDescription = "Abrir ${section.title}"
                    } else Modifier.clearAndSetSemantics { }),
                onClick = { if (isSelected) onOpen() else onSelect(section) }
            )
        }
    }
    }
}

private fun sectionDescription(section: VerticeDestination) = when (section) {
    VerticeDestination.ORDERS -> "Pedidos a proveedores"
    VerticeDestination.PAYMENTS -> "Pagos recurrentes"
    VerticeDestination.GAS -> "Control de cilindros de 45 kg"
    else -> ""
}
