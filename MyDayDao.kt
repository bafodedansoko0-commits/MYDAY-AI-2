package com.mydayai.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MyDayDao {
    @Query("SELECT * FROM activities ORDER BY startTime ASC")
    fun observeActivities(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities ORDER BY startTime ASC")
    suspend fun getAllActivities(): List<ActivityEntity>

    @Query("SELECT * FROM activities WHERE id = :id LIMIT 1")
    suspend fun getActivityById(id: String): ActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivity(activity: ActivityEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivities(activities: List<ActivityEntity>)

    @Query("DELETE FROM activities WHERE id = :id")
    suspend fun deleteActivity(id: String)

    @Query("UPDATE activities SET status = 'A_FAIRE', postponedMinutes = 0, completedAtMillis = NULL")
    suspend fun resetDailyStatuses()

    @Query("SELECT * FROM alarm_configs WHERE id = 1")
    fun observeAlarmConfig(): Flow<AlarmConfigEntity?>

    @Query("SELECT * FROM alarm_configs WHERE id = 1")
    suspend fun getAlarmConfig(): AlarmConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAlarmConfig(config: AlarmConfigEntity)

    @Query("SELECT * FROM course_configs WHERE id = 1")
    fun observeCourseConfig(): Flow<CourseConfigEntity?>

    @Query("SELECT * FROM course_configs WHERE id = 1")
    suspend fun getCourseConfig(): CourseConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCourseConfig(config: CourseConfigEntity)

    @Query("SELECT * FROM voice_configs WHERE id = 1")
    fun observeVoiceConfig(): Flow<VoiceConfigEntity?>

    @Query("SELECT * FROM voice_configs WHERE id = 1")
    suspend fun getVoiceConfig(): VoiceConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVoiceConfig(config: VoiceConfigEntity)

    @Query("SELECT * FROM sleep_configs WHERE id = 1")
    fun observeSleepConfig(): Flow<SleepConfigEntity?>

    @Query("SELECT * FROM sleep_configs WHERE id = 1")
    suspend fun getSleepConfig(): SleepConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSleepConfig(config: SleepConfigEntity)

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettingsEntity)

    @Query("SELECT * FROM habit_records")
    fun observeHabits(): Flow<List<HabitRecordEntity>>

    @Query("SELECT * FROM habit_records WHERE activityId = :activityId LIMIT 1")
    suspend fun getHabit(activityId: String): HabitRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveHabit(habit: HabitRecordEntity)

    @Query("SELECT * FROM history_logs ORDER BY timestampMillis DESC LIMIT 200")
    fun observeHistory(): Flow<List<HistoryLogEntity>>

    @Insert
    suspend fun insertHistory(log: HistoryLogEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM triggered_guards WHERE triggerKey = :key)")
    suspend fun hasTriggered(key: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markTriggered(entry: TriggeredGuardEntity)

    @Query("DELETE FROM triggered_guards WHERE triggeredAtMillis < :olderThanMillis")
    suspend fun purgeOldTriggerGuards(olderThanMillis: Long)
}
