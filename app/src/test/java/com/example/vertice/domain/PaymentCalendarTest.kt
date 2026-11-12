package com.example.vertice.domain

import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.*
import com.example.vertice.ui.payments.preparePaymentCards
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PaymentCalendarTest {
    private val zone = ZoneId.of("America/Santiago")
    private val calendar = PaymentCalendar(OrderCalendar(zone))
    private val toteat = PaymentService("toteat", "Toteat", 5, 10, LocalTime.of(10, 0), 1)
    private val internet = PaymentService("internet", "Internet", 10, 15, LocalTime.of(11, 0), 1)
    @Test fun toteatUsesInclusiveFiveToTenWindow() {
        assertEquals((5..10).toList(), calendar.times(toteat, YearMonth.of(2026, 12)).map { it.atZone(zone).dayOfMonth })
    }
    @Test fun internetUsesInclusiveTenToFifteenWindow() {
        assertEquals((10..15).toList(), calendar.times(internet, YearMonth.of(2026, 12)).map { it.atZone(zone).dayOfMonth })
    }
    @Test fun noConfigurationMeansNoAlarmTimes() {
        assertTrue(calendar.times(toteat.copy(time = null, frequencyDays = null), YearMonth.of(2026, 12)).isEmpty())
    }
    @Test fun frequencyIsExplicitAndAnchoredAtWindowStart() {
        assertEquals(listOf(5, 7, 9), calendar.times(toteat.copy(frequencyDays = 2), YearMonth.of(2026, 12))
            .map { it.atZone(zone).dayOfMonth })
    }
    @Test fun currentPeriodUsesLocalCalendarAndYearRollover() {
        val clock = Clock.fixed(Instant.parse("2027-01-01T01:00:00Z"), ZoneOffset.UTC)
        val period = calendar.currentPeriod(clock)
        assertEquals(YearMonth.of(2026, 12), period)
        assertEquals(YearMonth.of(2027, 1), period.plusMonths(1))
    }
    @Test fun zoneChangeMovesInstantsButPreservesWindowAndTime() {
        var currentZone = zone
        val dynamic = PaymentCalendar(OrderCalendar { currentZone })
        val before = dynamic.times(toteat, YearMonth.of(2026, 12))
        currentZone = ZoneId.of("Asia/Tokyo")
        val after = dynamic.times(toteat, YearMonth.of(2026, 12))
        assertNotEquals(before, after)
        assertTrue(after.all { it.atZone(currentZone).hour == 10 })
    }
    @Test fun cardsOnlyExposeCurrentMonthAndToteatUrgencyIncreases() {
        fun cards(day: Int) = preparePaymentCards(PaymentsSnapshot(listOf(toteat, internet), listOf(
            PaymentOccurrence("now", "toteat", YearMonth.of(2026, 12), "Toteat", false),
            PaymentOccurrence("future", "toteat", YearMonth.of(2027, 1), "Toteat", false))),
            Clock.fixed(LocalDate.of(2026, 12, day).atTime(12, 0).atZone(zone).toInstant(), zone), calendar = calendar)
        val early = cards(5).first()
        val late = cards(10).first()
        assertEquals("now", late.payment?.id)
        assertTrue(early.urgency!! < late.urgency!!)
        assertNull(cards(14).first().urgency)
        assertNull(cards(10).last().urgency)
    }
    @Test(expected = IllegalArgumentException::class) fun incompleteConfigurationIsRejected() {
        calendar.validate(toteat.copy(time = null))
    }
}
