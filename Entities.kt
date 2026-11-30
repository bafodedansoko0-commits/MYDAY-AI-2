package com.mydayai.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
enum class ActivityPriority {
    HAUTE, NORMALE, BASSE
}

@Serializable
enum class ActivityStatus {
    A_FAIRE, EN_COURS, TERMINEE, REPORTEE
}

@Serializable
enum class ActivityCategory {
    ROUTINE, REPAS, ETUDE, COURS, DETENTE, SOMMEIL
}

@Serializable
@Entity(tableName = "activities")
data class ActivityEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val startTime: String, // "HH:mm"
    val endTime: String,   // "HH:mm"
    val durationMinutes: Int,
    val voiceAnnouncement: String,
    val optionalRingtoneUri: String? = null,
    val priority: ActivityPriority = ActivityPriority.NORMALE,
    val repeatDaysCsv: String = "1,2,3,4,5,6,7", // ISO 1=Mon..7=Sun
    val status: ActivityStatus = ActivityStatus.A_FAIRE,
    val category: ActivityCategory = ActivityCategory.ROUTINE,
    val postponedMinutes: Int = 0,
    val isLockedCourse: Boolean = false,
    val completedAtMillis: Long? = null
) {
    fun repeatDaysSet(): Set<Int> =
        repeatDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
}

@Serializable
@Entity(tableName = "alarm_configs")
data class AlarmConfigEntity(
    @PrimaryKey val id: Int = 1,
    val enabled: Boolean = true,
    val temporarilyDisabledDate: String? = null, // YYYY-MM-DD
    val time: String = "06:00",
    val repeatDaysCsv: String = "1,2,3,4,5,6,7",
    val ringtoneUri: String? = null,
    val ringtoneLabel: String = "Sonnerie par défaut",
    val volume: Float = 0.85f,
    val snoozeMinutes: Int = 5,
    val voiceAfterDelaySeconds: Int = 4,
    val wakeVoiceScript: String =
        "Bonjour ! Il est 6 heures. Il est temps de te réveiller. Commence par faire ton lit, puis va te laver. Je te guiderai pour la suite de ta journée."
) {
    fun repeatDaysSet(): Set<Int> =
        repeatDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
}

@Serializable
@Entity(tableName = "course_configs")
data class CourseConfigEntity(
    @PrimaryKey val id: Int = 1,
    val enabled: Boolean = true,
    val vacationMode: Boolean = false,
    val weekdayStart: String = "08:00",
    val weekdayEnd: String = "16:30",
    val saturdayEnabled: Boolean = true,
    val saturdayStart: String = "08:00",
    val saturdayEnd: String = "14:30",
    val sundayEnabled: Boolean = false
)

@Serializable
@Entity(tableName = "voice_configs")
data class VoiceConfigEntity(
    @PrimaryKey val id: Int = 1,
    val enabled: Boolean = true,
    val preferredGender: String = "FEMALE", // FEMALE, MALE, AUTO
    val selectedVoiceName: String? = null,
    val speechRate: Float = 1.0f,
    val volume: Float = 0.9f,
    val autoReadActivities: Boolean = true
)

@Serializable
@Entity(tableName = "sleep_configs")
data class SleepConfigEntity(
    @PrimaryKey val id: Int = 1,
    val enabled: Boolean = true,
    val bedtime: String = "22:00",
    val wakeTime: String = "06:00",
    val silentModeEnabled: Boolean = true
)

@Serializable
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val darkMode: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val programRunning: Boolean = true,
    val lastActiveDate: String = ""
)

@Serializable
@Entity(tableName = "habit_records")
data class HabitRecordEntity(
    @PrimaryKey val activityId: String,
    val activityName: String,
    val samples: Int,
    val avgActualDuration: Float,
    val plannedDuration: Int
)

@Serializable
@Entity(tableName = "history_logs")
data class HistoryLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val activityId: String,
    val activityName: String,
    val action: String,
    val detail: String
)

@Serializable
@Entity(tableName = "triggered_guards")
data class TriggeredGuardEntity(
    @PrimaryKey val triggerKey: String,
    val triggeredAtMillis: Long
)
