package com.mydayai.app.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import com.mydayai.app.data.local.MyDayDatabase
import com.mydayai.app.voice.FrenchVoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmForegroundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var voiceEngine: FrenchVoiceEngine? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        voiceEngine = FrenchVoiceEngine(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (action == ACTION_REPEAT_VOICE) {
            CoroutineScope(Dispatchers.IO).launch {
                val dao = MyDayDatabase.getInstance(this@AlarmForegroundService).dao()
                val voiceCfg = dao.getVoiceConfig() ?: return@launch
                voiceEngine?.repeatLast(voiceCfg)
            }
            return START_STICKY
        }

        val title = intent?.getStringExtra("extra_title") ?: "MYDAY AI — Rappel"
        val spokenText = intent?.getStringExtra("extra_spoken_text") ?: ""
        val activityId = intent?.getStringExtra("extra_activity_id")
        val isWakeAlarm = intent?.getBooleanExtra("extra_is_wake", false) ?: false
        val playRingtone = intent?.getBooleanExtra("extra_play_ringtone", true) ?: true
        val ringtoneUriString = intent?.getStringExtra("extra_ringtone_uri")
        val volume = intent?.getFloatExtra("extra_volume", 0.85f) ?: 0.85f
        val delaySeconds = intent?.getIntExtra("extra_voice_delay", 4) ?: 4

        acquireWakeLock()
        val notification = NotificationHelper.buildAlarmForegroundNotification(
            context = this,
            title = title,
            body = spokenText.ifBlank { title },
            activityId = activityId,
            isWakeAlarm = isWakeAlarm
        )
        startForeground(NotificationHelper.ALARM_NOTIFICATION_ID, notification)

        if (playRingtone) {
            startRingtone(ringtoneUriString, volume, loop = isWakeAlarm)
        }

        if (spokenText.isNotBlank()) {
            val delayMs = if (playRingtone) delaySeconds * 1000L else 300L
            mainHandler.postDelayed({
                CoroutineScope(Dispatchers.IO).launch {
                    val dao = MyDayDatabase.getInstance(this@AlarmForegroundService).dao()
                    val voiceCfg = dao.getVoiceConfig()
                    if (voiceCfg != null && voiceCfg.enabled) {
                        // Lower ringtone volume slightly while voice speaks
                        mediaPlayer?.setVolume(volume * 0.25f, volume * 0.25f)
                        voiceEngine?.speak(spokenText, voiceCfg)
                    }
                }
            }, delayMs)
        }

        if (!isWakeAlarm) {
            mainHandler.postDelayed({ stopSelf() }, 30_000L)
        }

        return START_STICKY
    }

    private fun startRingtone(uriStr: String?, volume: Float, loop: Boolean) {
        stopRingtone()
        try {
            val uri: Uri = if (!uriStr.isNullOrBlank()) {
                Uri.parse(uriStr)
            } else {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmForegroundService, uri)
                isLooping = loop
                setVolume(volume, volume)
                prepare()
                start()
            }
        } catch (_: Exception) {
            // Device without default alarm sound
        }
    }

    private fun stopRingtone() {
        mediaPlayer?.run {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "MyDayAI::AlarmWakeLock"
        ).apply {
            acquire(60_000L)
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        stopRingtone()
        voiceEngine?.shutdown()
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.mydayai.app.STOP_ALARM"
        const val ACTION_REPEAT_VOICE = "com.mydayai.app.REPEAT_VOICE"
    }
}
