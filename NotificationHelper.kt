package com.mydayai.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.mydayai.app.MainActivity

object NotificationHelper {
    const val CHANNEL_ALARM = "myday_alarm_channel"
    const val CHANNEL_ACTIVITY = "myday_activity_channel"
    const val ALARM_NOTIFICATION_ID = 1001

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            "Réveil MYDAY AI",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alarmes matinales et sonneries vocales prioritaires"
            enableVibration(true)
            setSound(null, null) // Audio géré par AlarmForegroundService
        }

        val activityChannel = NotificationChannel(
            CHANNEL_ACTIVITY,
            "Rappels d'activités",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Annonces vocales et rappels du programme quotidien"
        }

        manager.createNotificationChannel(alarmChannel)
        manager.createNotificationChannel(activityChannel)
    }

    fun buildAlarmForegroundNotification(
        context: Context,
        title: String,
        body: String,
        activityId: String?,
        isWakeAlarm: Boolean
    ): Notification {
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("extra_active_alarm_title", title)
            putExtra("extra_activity_id", activityId)
            putExtra("extra_is_wake", isWakeAlarm)
        }
        val openPending = PendingIntent.getActivity(
            context,
            900,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_STOP_ALARM
        }
        val stopPending = PendingIntent.getBroadcast(
            context,
            901,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_SNOOZE_5
            putExtra("extra_activity_id", activityId)
            putExtra("extra_is_wake", isWakeAlarm)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            902,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val repeatIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_REPEAT_VOICE
        }
        val repeatPending = PendingIntent.getBroadcast(
            context,
            903,
            repeatIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setFullScreenIntent(openPending, true)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_media_pause, "Arrêter", stopPending)
            .addAction(android.R.drawable.ic_popup_reminder, "Reporter 5 min", snoozePending)
            .addAction(android.R.drawable.ic_btn_speak_now, "Répéter", repeatPending)
            .build()
    }
}
