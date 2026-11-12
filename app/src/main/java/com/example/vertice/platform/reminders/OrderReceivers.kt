package com.example.vertice.platform.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.vertice.app.VerticeApplication
import kotlinx.coroutines.launch

class OrderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.takeIf { it.scheme == "vertice" && it.authority == "order-alarm" }
            ?.lastPathSegment ?: return
        val pending = goAsync()
        val graph = (context.applicationContext as VerticeApplication).graph
        graph.scope.launch {
            try { graph.orders.receive(id) }
            catch (error: Exception) { Log.e("VerticeReminders", "No se pudo procesar el aviso", error) }
            finally { pending.finish() }
        }
    }
}

class OrderRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
                AndroidOrderScheduler.RECOVERY_ACTION,
                Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED,
                "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED")) return
        val pending = goAsync()
        val graph = (context.applicationContext as VerticeApplication).graph
        graph.scope.launch {
            try { graph.refreshAll() }
            catch (error: Exception) { Log.e("VerticeReminders", "Recuperación pendiente", error) }
            finally { pending.finish() }
        }
    }
}
