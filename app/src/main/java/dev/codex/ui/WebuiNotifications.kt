package dev.codex.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object WebuiNotifications {
    private const val ChannelId = "codex_task_completion"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            ChannelId,
            "任务完成",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Codex 完成一个任务时通知"
        }
        manager.createNotificationChannel(channel)
    }

    fun permissionGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showTaskCompleted(context: Context, title: String) {
        if (!permissionGranted(context)) return
        createChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("任务完成")
            .setContentText(title.ifBlank { "Codex 已完成当前任务" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(title.ifBlank { "Codex 已完成当前任务" }))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        NotificationManagerCompat.from(context).notify(
            (title.hashCode() and Int.MAX_VALUE).takeIf { it != 0 } ?: 1,
            notification,
        )
    }
}
