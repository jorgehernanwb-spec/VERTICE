package com.example.vertice.platform.reminders

import android.content.*
import android.util.Log
import com.example.vertice.app.VerticeApplication
import kotlinx.coroutines.launch

class PaymentAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.takeIf { it.scheme == "vertice" && it.authority == "payment-alarm" }?.lastPathSegment ?: return
        val pending = goAsync()
        val graph = (context.applicationContext as VerticeApplication).graph
        graph.scope.launch {
            try { graph.payments.receive(id) }
            catch (error: Exception) { Log.e("VerticePayments", "Aviso pendiente de recuperación", error) }
            finally { pending.finish() }
        }
    }
}
class PaymentResponseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val uri = intent.data?.takeIf { it.scheme == "vertice" && it.authority == "payment-response" } ?: return
        val parts = uri.pathSegments.takeIf { it.size == 2 } ?: return
        val revision = parts[1].toIntOrNull() ?: return
        val pending = goAsync()
        val graph = (context.applicationContext as VerticeApplication).graph
        graph.scope.launch {
            try { graph.payments.respondFromNotification(parts[0], revision) }
            catch (error: Exception) { Log.e("VerticePayments", "No se pudo registrar el pago", error) }
            finally { pending.finish() }
        }
    }
}
