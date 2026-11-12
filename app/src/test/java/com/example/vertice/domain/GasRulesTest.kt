package com.example.vertice.domain

import com.example.vertice.domain.model.*
import com.example.vertice.domain.usecase.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class GasRulesTest {
    private val start = Instant.parse("2026-12-01T00:00:00Z")
    private val now = start.plus(Duration.ofDays(50))
    private fun day(value: Long) = start.plus(Duration.ofDays(value))
    @Test fun firstOpenCycleHasNoDurationOrEstimate() {
        val result = GasRules.statistics(listOf(GasCycle("first", start)), now)
        assertNull(result.average); assertNull(result.nextChange); assertEquals(0, result.completedCycles)
    }
    @Test fun arithmeticMeanUsesOnlyClosedCyclesAndEstimatesFromCurrentInstallation() {
        val cycles = listOf(GasCycle("a", day(0), day(10)), GasCycle("b", day(10), day(30)), GasCycle("c", day(30)))
        val result = GasRules.statistics(cycles, now)
        assertEquals(Duration.ofDays(15), result.average)
        assertEquals(day(45), result.nextChange)
        assertEquals(2, result.completedCycles)
    }
    @Test fun invalidAndFutureClosedCyclesAreExcluded() {
        val cycles = listOf(GasCycle("zero", start, start), GasCycle("negative", day(2), day(1)),
            GasCycle("future", day(40), day(60)), GasCycle("other", day(1), day(4), 15),
            GasCycle("valid", day(0), day(10)), GasCycle("active", day(10)))
        assertEquals(1, GasRules.statistics(cycles, now).completedCycles)
        assertEquals(Duration.ofDays(10), GasRules.statistics(cycles, now).average)
    }
    @Test fun elapsedHoursRespectDstRatherThanAssumingTwentyFourHoursPerDate() {
        val zone = ZoneId.of("America/Santiago")
        val before = LocalDateTime.of(2026, 9, 5, 12, 0).atZone(zone).toInstant()
        val after = LocalDateTime.of(2026, 9, 6, 12, 0).atZone(zone).toInstant()
        assertEquals(Duration.ofHours(23), GasRules.statistics(listOf(GasCycle("a", before, after)), now).average)
    }
    @Test fun twoDifferentChangesInSameDayAreValid() {
        val cycles = listOf(GasCycle("a", start.plusSeconds(3600)))
        GasRules.validateNew(cycles, start.plusSeconds(7200), now)
    }
    @Test(expected = IllegalArgumentException::class) fun newDateCannotBeFuture() {
        GasRules.validateNew(emptyList(), now.plusSeconds(1), now)
    }
    @Test(expected = IllegalArgumentException::class) fun newDateCannotPrecedeCurrentInstallation() {
        GasRules.validateNew(listOf(GasCycle("current", day(5))), day(4), now)
    }
    @Test(expected = IllegalArgumentException::class) fun correctionCannotCrossNextBoundary() {
        GasRules.validateCorrection(listOf(GasCycle("a", day(0), day(10)), GasCycle("b", day(10))), "a", day(11), now)
    }
    @Test fun validHistoricalCorrectionMustRemainBetweenNeighbors() {
        GasRules.validateCorrection(listOf(GasCycle("a", day(0), day(10)), GasCycle("b", day(10), day(20)),
            GasCycle("c", day(20))), "b", day(12), now)
    }
    @Test fun reminderNeedsStatisticsAndExplicitConfigurationAndPrecedesEstimate() {
        val calendar = OrderCalendar(ZoneOffset.UTC)
        val statistics = GasStatistics(Duration.ofDays(10), 1, day(20).plusSeconds(12 * 3600))
        assertNull(GasRules.reminderAt(statistics, GasSettings(), calendar))
        assertNull(GasRules.reminderAt(GasStatistics(null, 0, null), GasSettings(2, LocalTime.NOON), calendar))
        assertEquals(day(18).plusSeconds(9 * 3600), GasRules.reminderAt(statistics, GasSettings(2, LocalTime.of(9, 0)), calendar))
        assertNull(GasRules.reminderAt(statistics, GasSettings(0, LocalTime.of(15, 0)), calendar))
    }
    @Test(expected = IllegalArgumentException::class) fun negativeAdvanceIsRejected() {
        GasRules.validateSettings(GasSettings(-1, LocalTime.NOON))
    }
}
