package com.example.vertice.platform.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vertice.domain.model.ReminderPlan
import com.example.vertice.domain.model.OrderOccurrence
import com.example.vertice.domain.model.OrderStatus
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.util.UUID

class OrderSchedulerTest {
    @Test fun notificationContainsTwoDistinctImmutableBroadcastActionsWithoutAnOpenScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val order = OrderOccurrence("test-action-${UUID.randomUUID()}", "test-supplier",
            LocalDate.of(2026, 11, 17), "Prueba", OrderStatus.PENDING, 4)
        val notification = AndroidOrderScheduler(context).notificationFor(order)
        try {
            assertEquals(listOf("Pedido realizado", "No necesito pedir"), notification.actions.map { it.title.toString() })
            assertNotEquals(notification.actions[0].actionIntent, notification.actions[1].actionIntent)
            if (Build.VERSION.SDK_INT >= 31) notification.actions.forEach {
                assertTrue(it.actionIntent.isImmutable)
                assertTrue(it.actionIntent.isBroadcast)
            }
        } finally { notification.actions.forEach { it.actionIntent.cancel() } }
    }
    @Test fun schedulerReportsRealPermissionStateAndCleansUpItsAlarm() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scheduler = AndroidOrderScheduler(context)
        val plan = ReminderPlan("test-${UUID.randomUUID()}", "test-order", Instant.now().plusSeconds(86400), 0, false, "PENDING")
        val blockedByPermission = (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
            Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) ||
            (Build.VERSION.SDK_INT >= 31 && !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
        try {
            val result = scheduler.schedule(plan)
            if (blockedByPermission) assertNotNull(result)
            else assertEquals(scheduler.diagnose(), result)
        } finally { scheduler.cancel(plan) }
    }
}
