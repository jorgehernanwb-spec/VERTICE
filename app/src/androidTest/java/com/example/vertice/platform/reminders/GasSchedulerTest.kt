package com.example.vertice.platform.reminders

import android.app.Notification
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vertice.domain.model.GasPlan
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.util.UUID

class GasSchedulerTest {
    @Test fun gasNotificationClearlyStatesThatItIsAnEstimate() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val notification = AndroidGasScheduler(context) {}.notificationFor(Instant.parse("2027-01-01T12:00:00Z"))
        assertTrue(notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("no una medición"))
        assertNotNull(notification.contentIntent)
    }
    @Test fun alarmSchedulingReportsRealPermissionStateAndCanBeCancelled() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scheduler = AndroidGasScheduler(context) {}
        val plan = GasPlan("test-${UUID.randomUUID()}", "test-cycle", Instant.now().plusSeconds(86400), 0)
        try { assertEquals(scheduler.diagnose(), scheduler.schedule(plan)) }
        finally { scheduler.cancel(plan) }
    }
}
