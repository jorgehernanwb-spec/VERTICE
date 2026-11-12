package com.example.vertice.platform.reminders

import android.Manifest
import android.app.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.vertice.domain.model.*
import com.example.vertice.domain.repository.PermissionStatus

class AndroidPermissionStatus(private val context: Context) : PermissionStatus {
    override fun read(): DevicePermissions {
        val notifications = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
        val exact = Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        val channels = mapOf(RecordCategory.ORDERS to AndroidOrderScheduler.CHANNEL,
            RecordCategory.PAYMENTS to AndroidPaymentScheduler.CHANNEL, RecordCategory.GAS to AndroidGasScheduler.CHANNEL)
        val blocked = if (Build.VERSION.SDK_INT < 26) emptySet() else channels.filterValues {
            context.getSystemService(NotificationManager::class.java).getNotificationChannel(it)?.importance == NotificationManager.IMPORTANCE_NONE
        }.keys
        return DevicePermissions(notifications, exact, blocked)
    }
}
