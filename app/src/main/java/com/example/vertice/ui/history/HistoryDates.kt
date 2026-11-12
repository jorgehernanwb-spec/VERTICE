package com.example.vertice.ui.history

import java.time.*

// Material 3 representa las fechas del calendario a medianoche UTC, no en la zona local.
fun historyPickerMillis(date: LocalDate): Long = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
fun historyPickerDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
