package com.example.vertice.platform.reminders

import android.annotation.SuppressLint
import android.app.*
import android.content.*
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.vertice.MainActivity
import com.example.vertice.R
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.GasScheduler
import java.time.*
import java.time.format.DateTimeFormatter

class AndroidGasScheduler(private val context: Context, private val recovery: () -> Unit) : GasScheduler {
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val transport = AndroidAlarmTransport(context, CHANNEL, GasAlarmReceiver::class.java, "gas-alarm")
    init {
        if (Build.VERSION.SDK_INT >= 26) notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Estimación de gas", NotificationManager.IMPORTANCE_DEFAULT))
    }
    override fun ensureRecovery() = recovery()
    override fun diagnose(): String? = transport.diagnose()
    override fun schedule(plan: GasPlan): String? = transport.schedule(plan.id, plan.fireAt)
    override fun cancel(plan: GasPlan) = transport.cancel(plan.id)
    override fun dismiss(sourceId: String) { notifications.cancel("gas:$sourceId", 0) }
    @SuppressLint("MissingPermission")
    override fun notify(cycle: GasCycle, estimatedChange: Instant): Boolean {
        if (diagnose() != null) return false
        return try {
            notifications.notify("gas:${cycle.id}", 0, notificationFor(estimatedChange))
            true
        } catch (_: SecurityException) { false }
    }
    fun notificationFor(estimatedChange: Instant): Notification {
        val open = PendingIntent.getActivity(context, 5,
            Intent(context, MainActivity::class.java).putExtra("open_gas", true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val date = estimatedChange.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
        return NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_order_notification)
            .setContentTitle("Gas de 45 kg · aviso preventivo")
            .setContentText("Cambio estimado: $date. Es una estimación, no una medición de gas.")
            .setContentIntent(open).setAutoCancel(true).build()
    }
    companion object { const val CHANNEL = "gas_estimates" }
}
