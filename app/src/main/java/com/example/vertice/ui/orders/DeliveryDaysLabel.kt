package com.example.vertice.ui.orders

import java.time.DayOfWeek

fun deliveryDaysLabel(days: Set<DayOfWeek>): String {
    val names = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")
    if (days.isEmpty()) return "Sin días configurados"
    if (days.size == 7) return "Todos los días"
    val groups = mutableListOf<MutableList<Int>>()
    days.map { it.value }.sorted().forEach { day ->
        if (groups.isNotEmpty() && groups.last().last() == day - 1) groups.last().add(day)
        else groups.add(mutableListOf(day))
    }
    val parts = groups.flatMap { group ->
        if (group.size >= 3) listOf("${names[group.first() - 1]} a ${names[group.last() - 1]}")
        else group.map { names[it - 1] }
    }
    return (if (parts.size == 1) parts.first() else parts.dropLast(1).joinToString(", ") + " y " + parts.last())
        .replaceFirstChar { it.uppercaseChar() }
}
