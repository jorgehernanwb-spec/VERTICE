package com.example.vertice.ui

import com.example.vertice.ui.orders.deliveryDaysLabel
import com.example.vertice.ui.history.*
import com.example.vertice.ui.gas.deviceZoneLabel
import org.junit.Assert.*
import org.junit.Test
import java.time.*
import java.util.Locale

class PresentationHelpersTest {
    @Test fun deliveryDaysAreReadableWithoutChangingTheirMeaning() {
        assertEquals("Martes y jueves", deliveryDaysLabel(setOf(DayOfWeek.THURSDAY, DayOfWeek.TUESDAY)))
        assertEquals("Lunes a sábado", deliveryDaysLabel((1..6).map(DayOfWeek::of).toSet()))
        assertEquals("Todos los días", deliveryDaysLabel(DayOfWeek.entries.toSet()))
        assertEquals("Sin días configurados", deliveryDaysLabel(emptySet()))
    }
    @Test fun datePickerRoundTripKeepsSelectedDayIncludingDstAndLeapDay() {
        listOf(LocalDate.of(2028, 2, 29), LocalDate.of(2026, 9, 6), LocalDate.of(2026, 12, 31)).forEach {
            assertEquals(it, historyPickerDate(historyPickerMillis(it)))
            assertEquals(0, Instant.ofEpochMilli(historyPickerMillis(it)).atZone(ZoneOffset.UTC).hour)
        }
    }
    @Test fun deviceZoneLabelUsesActualSeasonalOffsetWithoutFixedSantiagoAssumption() {
        val zone = ZoneId.of("America/Santiago")
        assertTrue(deviceZoneLabel(zone, Instant.parse("2026-01-15T12:00:00Z"), Locale.ROOT).contains("UTC-03:00"))
        assertTrue(deviceZoneLabel(zone, Instant.parse("2026-07-15T12:00:00Z"), Locale.ROOT).contains("UTC-04:00"))
        val gmt = deviceZoneLabel(ZoneId.of("GMT"), Instant.EPOCH, Locale.ROOT)
        assertTrue(gmt.contains("GMT")); assertTrue(gmt.contains("UTC+00:00"))
        assertFalse(gmt.contains("America/Santiago"))
    }
}
