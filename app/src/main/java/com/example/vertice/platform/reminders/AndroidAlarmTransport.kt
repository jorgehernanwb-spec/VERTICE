package com.example.vertice.platform.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.Instant

class AndroidAlarmTransport(private val context: Context, private val channel: String,
    private val receiver: Class<out BroadcastReceiver>, private val authority: String) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    fun diagnose(): String? {
        val notifications = context.getSystemService(NotificationManager::class.java)
        return when {
            Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                "Notificaciones bloqueadas: concede el permiso para recibir avisos."
            !NotificationManagerCompat.from(context).areNotificationsEnabled() ->
                "Las notificaciones de VÉRTICE están desactivadas en Android."
            Build.VERSION.SDK_INT >= 26 && notifications.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE ->
                "El canal de recordatorios está desactivado en Android."
            Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms() ->
                "Alarmas exactas bloqueadas: permite Alarmas y recordatorios en Android."
            else -> null
        }
    }
    @SuppressLint("ScheduleExactAlarm")
    fun schedule(id: String, fireAt: Instant): String? {
        diagnose()?.let { return it }
        return try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt.toEpochMilli(), pending(id))
            null
        } catch (_: SecurityException) { "Android bloqueó la alarma: revisa los permisos." }
        catch (_: IllegalStateException) { "Android no pudo programar más alarmas." }
    }
    fun cancel(id: String) { alarms.cancel(pending(id)) }
    private fun pending(id: String): PendingIntent = PendingIntent.getBroadcast(context, 0,
        Intent(context, receiver).setData(Uri.Builder().scheme("vertice").authority(authority).appendPath(id).build()),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
