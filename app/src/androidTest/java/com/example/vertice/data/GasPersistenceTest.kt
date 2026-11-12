package com.example.vertice.data

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vertice.data.local.*
import com.example.vertice.data.repository.RoomGasRepository
import com.example.vertice.domain.usecase.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.time.*
import java.util.UUID

class GasPersistenceTest {
    private lateinit var context: Context
    private lateinit var db: OrdersDatabase
    private lateinit var repository: RoomGasRepository
    private lateinit var name: String
    private val clock = Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC)
    private val calendar = OrderCalendar(ZoneOffset.UTC)
    private fun date(day: Int) = LocalDate.of(2026, 12, day).atStartOfDay().toInstant(ZoneOffset.UTC)
    @Before fun setup() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        name = "gas-test-${UUID.randomUUID()}.db"
        open()
    }
    private fun open() {
        db = Room.databaseBuilder(context, OrdersDatabase::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
        repository = RoomGasRepository(db, clock, calendar)
    }
    @After fun cleanup() { db.close(); context.deleteDatabase(name) }
    private suspend fun threeCycles() {
        repository.initialize()
        repository.register("a", date(1)); repository.register("b", date(11)); repository.register("c", date(21))
    }
    @Test fun firstRecordOnlyOpensTrackingAndSecondClosesPreviousAtomically() = runBlocking {
        repository.initialize(); repository.register("a", date(1))
        assertNull(repository.snapshot().cycles.single().endedAt)
        assertNull(GasRules.statistics(repository.snapshot().cycles, clock.instant()).average)
        repository.register("b", date(11))
        val cycles = repository.snapshot().cycles
        assertEquals(date(11), cycles.first().endedAt)
        assertEquals(1, cycles.count { it.endedAt == null })
        assertEquals(Duration.ofDays(10), GasRules.statistics(cycles, clock.instant()).average)
    }
    @Test fun concurrentDoubleTapAndSameInstantCannotDuplicateCycles() = runBlocking {
        repository.initialize()
        coroutineScope {
            launch { repository.register("same-request", date(20)) }
            launch { repository.register("same-request", date(20)) }
        }
        repository.register("different-request", date(20))
        assertEquals(1, repository.snapshot().cycles.size)
        assertEquals(1, repository.snapshot().cycles.count { it.endedAt == null })
    }
    @Test fun distinctChangesOnSameDayAreAccepted() = runBlocking {
        repository.initialize()
        repository.register("morning", date(20).plusSeconds(9 * 3600))
        repository.register("afternoon", date(20).plusSeconds(14 * 3600))
        assertEquals(2, repository.snapshot().cycles.size)
        assertEquals(Duration.ofHours(5), GasRules.statistics(repository.snapshot().cycles, clock.instant()).average)
    }
    @Test fun invalidNewDatesDoNotCloseOrAlterTheCurrentCycle() = runBlocking {
        repository.initialize(); repository.register("a", date(20))
        val before = repository.snapshot()
        for (invalid in listOf(date(19), clock.instant().plusSeconds(1))) {
            try { repository.register(UUID.randomUUID().toString(), invalid); fail("Invalid date accepted") }
            catch (_: IllegalArgumentException) { }
            assertEquals(before, repository.snapshot())
        }
    }
    @Test fun historicalCorrectionPreservesContinuityAndInvalidCorrectionRollsBack() = runBlocking {
        threeCycles()
        repository.correct("b", date(13))
        val corrected = repository.snapshot().cycles
        assertEquals(corrected[1].installedAt, corrected[0].endedAt)
        assertEquals(corrected[2].installedAt, corrected[1].endedAt)
        assertEquals(Duration.ofDays(12), Duration.between(corrected[0].installedAt, corrected[0].endedAt))
        val before = repository.snapshot()
        try { repository.correct("b", date(22)); fail("Crossed next cycle") }
        catch (_: IllegalArgumentException) { }
        assertEquals(before, repository.snapshot())
        repository.correct("c", date(22))
        val statistics = GasRules.statistics(repository.snapshot().cycles, clock.instant())
        assertEquals(Duration.ofHours(252), statistics.average)
        assertEquals(Instant.parse("2027-01-01T12:00:00Z"), statistics.nextChange)
    }
    @Test fun cyclesAndSettingsSurviveReopenWithoutExtraRecords() = runBlocking {
        threeCycles(); repository.configure(2, LocalTime.of(9, 0)); repository.generateReminder()
        val before = repository.snapshot()
        db.close(); open(); repository.initialize(); repository.generateReminder()
        assertEquals(before, repository.snapshot())
        assertEquals(1, repository.snapshot().plans.size)
    }
    @Test fun newCycleInvalidatesPreviousReminderAndKeepsItsHistory() = runBlocking {
        threeCycles(); repository.configure(2, LocalTime.of(9, 0)); repository.generateReminder()
        val old = repository.snapshot().plans.single()
        assertNotNull(repository.validPlan(old.id))
        repository.register("new", date(24)); repository.generateReminder()
        val after = repository.snapshot()
        assertNull(repository.validPlan(old.id))
        assertTrue(after.plans.first { it.id == old.id }.cancelled)
        assertEquals(4, after.cycles.size)
        assertEquals(1, after.cycles.count { it.endedAt == null })
        assertTrue(after.plans.any { it.cycleId == "new" && !it.cancelled })
    }
    @Test fun noReminderWithoutHistoryOrConfigurationAndCorrectionsReplan() = runBlocking {
        repository.initialize(); repository.register("a", date(1)); repository.configure(2, LocalTime.of(9, 0))
        repository.generateReminder(); assertTrue(repository.snapshot().plans.isEmpty())
        repository.register("b", date(11)); repository.register("c", date(21))
        repository.configure(null, null); repository.generateReminder()
        assertTrue(repository.snapshot().plans.isEmpty())
        repository.configure(2, LocalTime.of(9, 0)); repository.generateReminder()
        val old = repository.snapshot().plans.single()
        repository.correct("a", date(2)); repository.generateReminder()
        assertNull(repository.validPlan(old.id))
        val fresh = repository.snapshot().plans.first { !it.cancelled }
        assertNotEquals(old.fireAt, fresh.fireAt)
    }
}
