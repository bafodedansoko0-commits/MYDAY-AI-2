package com.mydayai.app.domain

import com.mydayai.app.data.local.ActivityEntity
import com.mydayai.app.data.local.AlarmConfigEntity
import com.mydayai.app.data.local.CourseConfigEntity
import com.mydayai.app.data.local.MyDayDao
import com.mydayai.app.data.local.SleepConfigEntity
import com.mydayai.app.data.local.VoiceConfigEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MyDayBackupPayload(
    val version: Int = 1,
    val activities: List<ActivityEntity>,
    val alarmConfig: AlarmConfigEntity,
    val courseConfig: CourseConfigEntity,
    val voiceConfig: VoiceConfigEntity,
    val sleepConfig: SleepConfigEntity
)

object BackupManager {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    suspend fun exportJson(dao: MyDayDao): String {
        val payload = MyDayBackupPayload(
            activities = dao.getAllActivities(),
            alarmConfig = dao.getAlarmConfig() ?: AlarmConfigEntity(),
            courseConfig = dao.getCourseConfig() ?: CourseConfigEntity(),
            voiceConfig = dao.getVoiceConfig() ?: VoiceConfigEntity(),
            sleepConfig = dao.getSleepConfig() ?: SleepConfigEntity()
        )
        return json.encodeToString(payload)
    }

    suspend fun restoreJson(dao: MyDayDao, rawJson: String) {
        val payload = json.decodeFromString<MyDayBackupPayload>(rawJson)
        dao.upsertActivities(payload.activities)
        dao.saveAlarmConfig(payload.alarmConfig)
        dao.saveCourseConfig(payload.courseConfig)
        dao.saveVoiceConfig(payload.voiceConfig)
        dao.saveSleepConfig(payload.sleepConfig)
    }
}
