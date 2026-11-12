package com.example.vertice.platform.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.vertice.MainActivity
import com.example.vertice.R
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.ReminderScheduler
import java.time.*

class AndroidOrderScheduler(private val context: Context) : ReminderScheduler {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    init {
        if (Build.VERSION.SDK_INT >= 26) notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Pedidos a proveedores", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private val transport = AndroidAlarmTransport(context, CHANNEL, OrderAlarmReceiver::class.java, "order-alarm")
    override fun diagnose(): String? = transport.diagnose()

    override fun ensureRecovery() {
        // Mantenimiento interno aproximado, sin notificación: amplía la ventana futura incluso
        // si todos los pedidos actuales fueron resueltos. No cambia las horas comerciales.
        val zone = ZoneId.systemDefault()
        val next = LocalDate.now(zone).plusDays(1).atTime(3, 0).atZone(zone).toInstant()
        val intent = Intent(context, OrderRecoveryReceiver::class.java).setAction(RECOVERY_ACTION)
        val pending = PendingIntent.getBroadcast(context, 3, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), pending)
    }

    override fun schedule(plan: ReminderPlan): String? = transport.schedule(plan.id, plan.fireAt)
    override fun cancel(plan: ReminderPlan) = transport.cancel(plan.id)
    override fun dismiss(sourceId: String) { notifications.cancel(sourceId, 0) }

    @SuppressLint("MissingPermission")
    override fun notify(order: OrderOccurrence): Boolean {
        if (diagnose() != null) return false
        return try {
            notifications.notify(order.id, 0, notificationFor(order))
            true
        } catch (_: SecurityException) { false }
    }

    fun notificationFor(order: OrderOccurrence): Notification {
        val open = Intent(context, MainActivity::class.java)
            .putExtra("open_orders", true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val content = PendingIntent.getActivity(context, 1, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_order_notification)
                .setContentTitle("Pedido · ${order.nameSnapshot}")
                .setContentText("Reparto ${order.deliveryDate}. Responde desde esta notificación.")
                .addAction(0, "Pedido realizado", responseIntent(order, OrderStatus.DONE))
                .addAction(0, "No necesito pedir", responseIntent(order, OrderStatus.NOT_NEEDED))
                .setContentIntent(content).setAutoCancel(true).build()
    }

    private fun responseIntent(order: OrderOccurrence, response: OrderStatus): PendingIntent {
        val intent = Intent(context, OrderResponseReceiver::class.java).setData(
            Uri.Builder().scheme("vertice").authority("order-response")
                .appendPath(order.id).appendPath(order.revision.toString()).appendPath(response.name).build())
        return PendingIntent.getBroadcast(context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        const val CHANNEL = "supplier_orders"
        const val RECOVERY_ACTION = "com.example.vertice.RECONCILE_ORDERS"
    }
}
