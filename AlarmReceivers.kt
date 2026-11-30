package com.mydayai.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.mydayai.app.data.local.HistoryLogEntity
import com.mydayai.app.data.local.MyDayDatabase
import com.mydayai.app.data.local.TriggeredGuardEntity
import com.mydayai.app.domain.CourseModeGuard
import com.mydayai.app.domain.SleepModeGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

class AlarmTriggerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val isWake = intent.getBooleanExtra("extra_is_wake", false)
        val isSnooze = intent.getBooleanExtra("extra_is_snooze", false)
        val activityId = intent.getStringExtra("extra_activity_id")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = MyDayDatabase.getInstance(context).dao()
                MyDayDatabase.ensureSeeded(dao)

                val now = LocalDateTime.now()
                val alarmConfig = dao.getAlarmConfig() ?: return@launch
                val courseConfig = dao.getCourseConfig() ?: return@launch
                val sleepConfig = dao.getSleepConfig() ?: return@launch

                if (isWake) {
                    val key = "${LocalDate.now()}_WAKE_${alarmConfig.time}_${if (isSnooze) System.currentTimeMillis() / 60000 else "MAIN"}"
                    if (!isSnooze && dao.hasTriggered(key)) return@launch
                    dao.markTriggered(TriggeredGuardEntity(key, System.currentTimeMillis()))

                    val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
                        putExtra("extra_title", "Réveil MYDAY AI — ${alarmConfig.time}")
                        putExtra("extra_spoken_text", alarmConfig.wakeVoiceScript)
                        putExtra("extra_is_wake", true)
                        putExtra("extra_play_ringtone", true)
                        putExtra("extra_ringtone_uri", alarmConfig.ringtoneUri)
                        putExtra("extra_volume", alarmConfig.volume)
                        putExtra("extra_voice_delay", alarmConfig.voiceAfterDelaySeconds)
                    }
                    ContextCompat.startForegroundService(context, serviceIntent)
                    dao.insertHistory(
                        HistoryLogEntity(
                            timestampMillis = System.currentTimeMillis(),
                            activityId = "act-reveil",
                            activityName = "Réveil",
                            action = "REVEIL",
                            detail = "Alarme déclenchée à ${alarmConfig.time}"
                        )
                    )
                    ExactAlarmScheduler.scheduleNextWakeAlarm(context, alarmConfig, now.plusMinutes(1))
                } else if (activityId != null) {
                    val activity = dao.getActivityById(activityId) ?: return@launch
                    val key = "${LocalDate.now()}_${activity.id}_${activity.startTime}"
                    if (!isSnooze && dao.hasTriggered(key)) return@launch

                    // Absolute Course Protection check
                    if (CourseModeGuard.shouldBlockPersonalActivity(activity, now, courseConfig)) {
                        dao.insertHistory(
                            HistoryLogEntity(
                                timestampMillis = System.currentTimeMillis(),
                                activityId = activity.id,
                                activityName = activity.name,
                                action = "COURS_BLOQUE",
                                detail = "Annonce bloquée par le mode Cours"
                            )
                        )
                        return@launch
                    }

                    // Sleep Protection check
                    if (SleepModeGuard.shouldSilenceActivity(activity.id, now.toLocalTime(), sleepConfig)) {
                        return@launch
                    }

                    dao.markTriggered(TriggeredGuardEntity(key, System.currentTimeMillis()))

                    val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
                        putExtra("extra_title", "${activity.startTime} — ${activity.name}")
                        putExtra("extra_spoken_text", activity.voiceAnnouncement)
                        putExtra("extra_activity_id", activity.id)
                        putExtra("extra_is_wake", false)
                        putExtra("extra_play_ringtone", activity.optionalRingtoneUri != null)
                        putExtra("extra_ringtone_uri", activity.optionalRingtoneUri)
                        putExtra("extra_volume", 0.75f)
                        putExtra("extra_voice_delay", 2)
                    }
                    ContextCompat.startForegroundService(context, serviceIntent)
                    dao.insertHistory(
                        HistoryLogEntity(
                            timestampMillis = System.currentTimeMillis(),
                            activityId = activity.id,
                            activityName = activity.name,
                            action = "ANNONCE",
                            detail = "Annonce vocale déclenchée à ${activity.startTime}"
                        )
                    )
                    ExactAlarmScheduler.scheduleNextActivityAlarm(context, activity, courseConfig, now.plusMinutes(1))
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_WAKE_ALARM = "com.mydayai.app.ACTION_WAKE_ALARM"
        const val ACTION_ACTIVITY_REMINDER = "com.mydayai.app.ACTION_ACTIVITY_REMINDER"
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_STOP_ALARM -> {
                context.startService(
                    Intent(context, AlarmForegroundService::class.java).apply {
                        action = AlarmForegroundService.ACTION_STOP
                    }
                )
            }
            ACTION_SNOOZE_5 -> {
                val activityId = intent.getStringExtra("extra_activity_id")
                val isWake = intent.getBooleanExtra("extra_is_wake", false)
                context.startService(
                    Intent(context, AlarmForegroundService::class.java).apply {
                        action = AlarmForegroundService.ACTION_STOP
                    }
                )
                ExactAlarmScheduler.scheduleSnooze(context, 5, activityId, isWake)
            }
            ACTION_REPEAT_VOICE -> {
                context.startService(
                    Intent(context, AlarmForegroundService::class.java).apply {
                        action = AlarmForegroundService.ACTION_REPEAT_VOICE
                    }
                )
            }
        }
    }

    companion object {
        const val ACTION_STOP_ALARM = "com.mydayai.app.NOTIF_STOP"
        const val ACTION_SNOOZE_5 = "com.mydayai.app.NOTIF_SNOOZE_5"
        const val ACTION_REPEAT_VOICE = "com.mydayai.app.NOTIF_REPEAT"
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = MyDayDatabase.getInstance(context).dao()
                MyDayDatabase.ensureSeeded(dao)
                ExactAlarmScheduler.rescheduleAll(context, dao)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
