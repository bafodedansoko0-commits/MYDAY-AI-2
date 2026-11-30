package com.mydayai.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mydayai.app.alarm.AlarmForegroundService
import com.mydayai.app.alarm.ExactAlarmScheduler
import com.mydayai.app.data.local.*
import com.mydayai.app.domain.BackupManager
import com.mydayai.app.domain.CourseModeGuard
import com.mydayai.app.domain.RescheduleProposal
import com.mydayai.app.domain.ScheduleIntelligenceEngine
import com.mydayai.app.voice.FrenchVoiceEngine
import com.mydayai.app.voice.FrenchVoiceOption
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

class MyDayViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = MyDayDatabase.getInstance(application).dao()
    val voiceEngine = FrenchVoiceEngine(application)

    val activities: StateFlow<List<ActivityEntity>> = dao.observeActivities()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val alarmConfig: StateFlow<AlarmConfigEntity> = dao.observeAlarmConfig()
        .map { it ?: AlarmConfigEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AlarmConfigEntity())

    val courseConfig: StateFlow<CourseConfigEntity> = dao.observeCourseConfig()
        .map { it ?: CourseConfigEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CourseConfigEntity())

    val voiceConfig: StateFlow<VoiceConfigEntity> = dao.observeVoiceConfig()
        .map { it ?: VoiceConfigEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VoiceConfigEntity())

    val sleepConfig: StateFlow<SleepConfigEntity> = dao.observeSleepConfig()
        .map { it ?: SleepConfigEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SleepConfigEntity())

    val settings: StateFlow<AppSettingsEntity> = dao.observeSettings()
        .map { it ?: AppSettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettingsEntity())

    val history: StateFlow<List<HistoryLogEntity>> = dao.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val habits: StateFlow<List<HabitRecordEntity>> = dao.observeHabits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _pendingProposal = MutableStateFlow<RescheduleProposal?>(null)
    val pendingProposal: StateFlow<RescheduleProposal?> = _pendingProposal.asStateFlow()

    init {
        viewModelScope.launch {
            MyDayDatabase.ensureSeeded(dao)
        }
    }

    fun markCompleted(activity: ActivityEntity) {
        viewModelScope.launch {
            dao.upsertActivity(
                activity.copy(
                    status = ActivityStatus.TERMINEE,
                    completedAtMillis = System.currentTimeMillis()
                )
            )
            dao.insertHistory(
                HistoryLogEntity(
                    timestampMillis = System.currentTimeMillis(),
                    activityId = activity.id,
                    activityName = activity.name,
                    action = "TERMINEE",
                    detail = "Activité marquée comme terminée"
                )
            )
            ExactAlarmScheduler.rescheduleAll(getApplication(), dao)
        }
    }

    fun postpone5Minutes(activity: ActivityEntity) {
        viewModelScope.launch {
            val todayIso = LocalDateTime.now().dayOfWeek.value
            val proposal = ScheduleIntelligenceEngine.proposeDelayAdaptation(
                activities = activities.value,
                delayedActivityId = activity.id,
                delayMinutes = 5,
                isoDayOfWeek = todayIso,
                courseConfig = courseConfig.value
            )
            if (proposal != null && proposal.changes.size > 1) {
                _pendingProposal.value = proposal
            } else {
                val newStart = CourseModeGuard.minutesToTime(CourseModeGuard.toMinutes(activity.startTime) + 5)
                val newEnd = CourseModeGuard.minutesToTime(CourseModeGuard.toMinutes(activity.endTime) + 5)
                dao.upsertActivity(
                    activity.copy(
                        startTime = newStart,
                        endTime = newEnd,
                        status = ActivityStatus.REPORTEE,
                        postponedMinutes = activity.postponedMinutes + 5
                    )
                )
                ExactAlarmScheduler.rescheduleAll(getApplication(), dao)
            }
        }
    }

    fun confirmProposal(accept: Boolean) {
        val proposal = _pendingProposal.value ?: return
        _pendingProposal.value = null
        if (!accept) return
        viewModelScope.launch {
            val map = activities.value.associateBy { it.id }.toMutableMap()
            for (ch in proposal.changes) {
                val existing = map[ch.activityId] ?: continue
                map[ch.activityId] = existing.copy(
                    startTime = ch.newStart,
                    endTime = ch.newEnd,
                    status = if (existing.id == proposal.changes.first().activityId) ActivityStatus.REPORTEE else existing.status
                )
            }
            dao.upsertActivities(map.values.toList())
            dao.insertHistory(
                HistoryLogEntity(
                    timestampMillis = System.currentTimeMillis(),
                    activityId = proposal.changes.first().activityId,
                    activityName = proposal.changes.first().activityName,
                    action = "REORGANISATION",
                    detail = proposal.summary
                )
            )
            ExactAlarmScheduler.rescheduleAll(getApplication(), dao)
        }
    }

    fun repeatAnnouncement(activity: ActivityEntity) {
        val text = activity.voiceAnnouncement.ifBlank {
            "Il est ${activity.startTime}. Activité : ${activity.name}."
        }
        voiceEngine.speak(text, voiceConfig.value)
    }

    fun stopVoice() = voiceEngine.stop()

    fun getFrenchVoices(): List<FrenchVoiceOption> = voiceEngine.getFrenchVoices()

    fun saveActivity(activity: ActivityEntity) {
        viewModelScope.launch {
            dao.upsertActivity(activity)
            ExactAlarmScheduler.rescheduleAll(getApplication(), dao)
        }
    }

    fun deleteActivity(id: String) {
        viewModelScope.launch {
            dao.deleteActivity(id)
            ExactAlarmScheduler.rescheduleAll(getApplication(), dao)
        }
    }

    fun updateAlarmConfig(updated: AlarmConfigEntity) {
        viewModelScope.launch {
            dao.saveAlarmConfig(updated)
            ExactAlarmScheduler.scheduleNextWakeAlarm(getApplication(), updated)
        }
    }

    fun updateCourseConfig(updated: CourseConfigEntity) {
        viewModelScope.launch {
            dao.saveCourseConfig(updated)
            ExactAlarmScheduler.rescheduleAll(getApplication(), dao)
        }
    }

    fun updateVoiceConfig(updated: VoiceConfigEntity) {
        viewModelScope.launch {
            dao.saveVoiceConfig(updated)
        }
    }

    fun updateSettings(updated: AppSettingsEntity) {
        viewModelScope.launch {
            dao.saveSettings(updated)
            ExactAlarmScheduler.rescheduleAll(getApplication(), dao)
        }
    }

    fun stopActiveAlarmService() {
        val ctx = getApplication<Application>()
        ctx.startService(
            Intent(ctx, AlarmForegroundService::class.java).apply {
                action = AlarmForegroundService.ACTION_STOP
            }
        )
    }

    fun testRingtoneAndVoice() {
        val ctx = getApplication<Application>()
        val alarm = alarmConfig.value
        val intent = Intent(ctx, AlarmForegroundService::class.java).apply {
            putExtra("extra_title", "Test du Réveil MYDAY AI")
            putExtra("extra_spoken_text", alarm.wakeVoiceScript)
            putExtra("extra_is_wake", false)
            putExtra("extra_play_ringtone", true)
            putExtra("extra_ringtone_uri", alarm.ringtoneUri)
            putExtra("extra_volume", alarm.volume)
            putExtra("extra_voice_delay", 3)
        }
        ctx.startForegroundService(intent)
    }

    suspend fun exportBackup(): String = BackupManager.exportJson(dao)

    fun importBackup(rawJson: String) {
        viewModelScope.launch {
            BackupManager.restoreJson(dao, rawJson)
            ExactAlarmScheduler.rescheduleAll(getApplication(), dao)
        }
    }

    fun disableAlarmToday() {
        val today = LocalDate.now().toString()
        updateAlarmConfig(alarmConfig.value.copy(temporarilyDisabledDate = today))
    }

    override fun onCleared() {
        voiceEngine.shutdown()
        super.onCleared()
    }
}
