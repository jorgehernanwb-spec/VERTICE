package com.example.vertice.platform.reminders

import android.annotation.SuppressLint
import android.app.*
import android.content.*
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.vertice.MainActivity
import com.example.vertice.R
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.PaymentScheduler

class AndroidPaymentScheduler(private val context: Context, private val recovery: () -> Unit) : PaymentScheduler {
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val transport = AndroidAlarmTransport(context, CHANNEL, PaymentAlarmReceiver::class.java, "payment-alarm")
    init {
        if (Build.VERSION.SDK_INT >= 26) notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Pagos recurrentes", NotificationManager.IMPORTANCE_DEFAULT))
    }
    override fun ensureRecovery() = recovery()
    override fun diagnose(): String? = transport.diagnose()
    override fun schedule(plan: PaymentPlan): String? = transport.schedule(plan.id, plan.fireAt)
    override fun cancel(plan: PaymentPlan) = transport.cancel(plan.id)
    override fun dismiss(sourceId: String) { notifications.cancel("payment:$sourceId", 0) }
    @SuppressLint("MissingPermission")
    override fun notify(payment: PaymentOccurrence, revision: Int): Boolean {
        if (diagnose() != null) return false
        return try {
            notifications.notify("payment:${payment.id}", 0, notificationFor(payment, revision))
            true
        } catch (_: SecurityException) { false }
    }
    fun notificationFor(payment: PaymentOccurrence, revision: Int): Notification {
        val open = PendingIntent.getActivity(context, 4,
            Intent(context, MainActivity::class.java).putExtra("open_payments", true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val paid = PendingIntent.getBroadcast(context, 0,
            Intent(context, PaymentResponseReceiver::class.java).setData(
                Uri.Builder().scheme("vertice").authority("payment-response").appendPath(payment.id)
                    .appendPath(revision.toString()).build()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_order_notification)
            .setContentTitle("Pago · ${payment.nameSnapshot}").setContentText("Mes ${payment.period} · Pendiente")
            .setContentIntent(open).addAction(0, "Pagado", paid).setAutoCancel(true).build()
    }
    companion object { const val CHANNEL = "recurring_payments" }
}
