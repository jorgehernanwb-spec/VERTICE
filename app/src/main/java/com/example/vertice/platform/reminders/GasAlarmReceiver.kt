package com.example.vertice.platform.reminders

import android.content.*
import android.util.Log
import com.example.vertice.app.VerticeApplication
import kotlinx.coroutines.launch

class GasAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.takeIf { it.scheme == "vertice" && it.authority == "gas-alarm" }?.lastPathSegment ?: return
        val pending = goAsync()
        val graph = (context.applicationContext as VerticeApplication).graph
        graph.scope.launch {
            try { graph.gas.receive(id) }
            catch (error: Exception) { Log.e("VerticeGas", "Aviso de gas pendiente de recuperación", error) }
            finally { pending.finish() }
        }
    }
}
