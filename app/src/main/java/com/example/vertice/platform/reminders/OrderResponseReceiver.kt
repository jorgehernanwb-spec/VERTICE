package com.example.vertice.platform.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.vertice.app.VerticeApplication
import com.example.vertice.domain.model.OrderStatus
import kotlinx.coroutines.launch

class OrderResponseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val uri = intent.data?.takeIf { it.scheme == "vertice" && it.authority == "order-response" } ?: return
        val parts = uri.pathSegments.takeIf { it.size == 3 } ?: return
        val revision = parts[1].toIntOrNull() ?: return
        val response = OrderStatus.entries.firstOrNull { it.name == parts[2] && it != OrderStatus.PENDING } ?: return
        val pending = goAsync()
        val graph = (context.applicationContext as VerticeApplication).graph
        graph.scope.launch {
            try { graph.orders.respondFromReminder(parts[0], revision, response) }
            catch (error: Exception) { Log.e("VerticeReminders", "No se pudo registrar la respuesta", error) }
            finally { pending.finish() }
        }
    }
}
