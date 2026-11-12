package com.example.vertice.domain

import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.OrderCalendar
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class OrderCalendarTest {
    @Test fun changingZoneProviderRecalculatesInstantsWithoutChangingDeliveryDate() {
        var zone = ZoneId.of("America/Santiago")
        val calendar = OrderCalendar { zone }
        val date = LocalDate.of(2026, 11, 17)
        val before = calendar.reminderTimes(date)
        zone = ZoneId.of("Europe/Madrid")
        val after = calendar.reminderTimes(date)
        assertEquals(5, after.size)
        assertNotEquals(before, after)
        assertEquals(listOf(22, 23, 0, 1, 2), after.map { it.atZone(zone).hour })
    }
    private val calendar = OrderCalendar(ZoneId.of("America/Santiago"))

    @Test fun mondayDeliveryRequiresSundayOrder() {
        assertEquals(LocalDate.of(2026, 11, 15), calendar.orderDate(LocalDate.of(2026, 11, 16)))
    }
    @Test fun fiveRemindersBelongToOneDeliveryAcrossMidnight() {
        val date = LocalDate.of(2026, 11, 17)
        val times = calendar.reminderTimes(date).map { it.atZone(calendar.zone) }
        assertEquals(listOf(22, 23, 0, 1, 2), times.map { it.hour })
        assertEquals(listOf(date.minusDays(1), date.minusDays(1), date, date, date), times.map { it.toLocalDate() })
    }
    @Test fun customDaytimeStaysOnOrderDate() {
        val date = LocalDate.of(2026, 11, 17)
        val times = calendar.reminderTimes(date, LocalTime.of(10, 0)).map { it.atZone(calendar.zone) }
        assertEquals(date.minusDays(1).atTime(10, 0), times.first().toLocalDateTime())
        assertEquals(date.atTime(2, 0), times.last().toLocalDateTime())
    }
    @Test fun onlyConfiguredDeliveryDaysAreGenerated() {
        val supplier = Supplier("a", "Edelstoff", setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY))
        val dates = calendar.deliveryDates(supplier, LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 22))
        assertEquals(listOf(LocalDate.of(2026, 11, 17), LocalDate.of(2026, 11, 19)), dates)
        assertTrue(calendar.deliveryDates(supplier.copy(active = false), dates.first(), dates.last()).isEmpty())
    }
    @Test fun dstGapUsesFirstValidInstantAndDoesNotDuplicateAlarms() {
        val gap = LocalDateTime.of(2026, 9, 6, 0, 30)
        val transition = calendar.zone.rules.getTransition(gap)!!
        assertEquals(transition.dateTimeAfter.atZone(calendar.zone).toInstant(), calendar.resolveLocal(gap))
        val times = calendar.reminderTimes(gap.toLocalDate())
        assertEquals(times.distinct(), times)
    }
    @Test fun ambiguousTimeUsesFirstOffset() {
        val calendar = OrderCalendar(ZoneId.of("Europe/Berlin"))
        val local = LocalDateTime.of(2026, 10, 25, 2, 30)
        assertEquals(local.toInstant(calendar.zone.rules.getValidOffsets(local).first()), calendar.resolveLocal(local))
    }
    @Test(expected = IllegalArgumentException::class) fun blankSupplierIsRejected() {
        calendar.validate(Supplier("a", " ", setOf(DayOfWeek.MONDAY)))
    }
    @Test(expected = IllegalArgumentException::class) fun supplierWithoutDaysIsRejected() {
        calendar.validate(Supplier("a", "Nombre", emptySet()))
    }
}
