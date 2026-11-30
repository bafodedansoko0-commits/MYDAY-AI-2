package com.mydayai.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.mydayai.app.data.local.ActivityCategory
import com.mydayai.app.data.local.ActivityEntity
import com.mydayai.app.data.local.ActivityStatus
import com.mydayai.app.data.local.AlarmConfigEntity
import com.mydayai.app.data.local.CourseConfigEntity
import com.mydayai.app.data.local.MyDayDao
import com.mydayai.app.domain.CourseModeGuard
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs

object ExactAlarmScheduler {

    const val WAKE_ALARM_REQUEST_CODE = 10000

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun requestCodeForActivity(activityId: String): Int {
        return 20000 + (abs(activityId.hashCode()) % 50000)
    }

    suspend fun rescheduleAll(context: Context, dao: MyDayDao) {
        if (!canScheduleExactAlarms(context)) return

        val alarmConfig = dao.getAlarmConfig() ?: return
        val courseConfig = dao.getCourseConfig() ?: return
        val settings = dao.getSettings()
        if (settings != null && !settings.programRunning) return

        val now = LocalDateTime.now()
        scheduleNextWakeAlarm(context, alarmConfig, now)

        val activities = dao.getAllActivities()
        for (act in activities) {
            scheduleNextActivityAlarm(context, act, courseConfig, now)
        }
    }

    fun scheduleNextWakeAlarm(
        context: Context,
        alarmConfig: AlarmConfigEntity,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_WAKE_ALARM
            putExtra("extra_is_wake", true)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            WAKE_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!alarmConfig.enabled || !canScheduleExactAlarms(context)) {
            alarmManager.cancel(pending)
            return false
        }

        val parts = alarmConfig.time.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 6
        val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val repeatDays = alarmConfig.repeatDaysSet()
        if (repeatDays.isEmpty()) return false

        var candidate: LocalDateTime? = null
        for (offset in 0..7) {
            val d = now.toLocalDate().plusDays(offset.toLong())
            if (d.toString() == alarmConfig.temporarilyDisabledDate) continue
            if (d.dayOfWeek.value !in repeatDays) continue
            val dt = d.atTime(hour, min)
            if (dt.isAfter(now.plusSeconds(5))) {
                candidate = dt
                break
            }
        }
        val targetTime = candidate ?: return false
        val triggerMillis = targetTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val info = AlarmManager.AlarmClockInfo(triggerMillis, pending)
        alarmManager.setAlarmClock(info, pending)
        return true
    }

    fun scheduleNextActivityAlarm(
        context: Context,
        activity: ActivityEntity,
        courseConfig: CourseConfigEntity,
        now: LocalDateTime = LocalDateTime.now()
    ): Boolean {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val reqCode = requestCodeForActivity(activity.id)
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_ACTIVITY_REMINDER
            putExtra("extra_activity_id", activity.id)
            putExtra("extra_is_wake", false)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!canScheduleExactAlarms(context) ||
            activity.status == ActivityStatus.TERMINEE ||
            activity.category == ActivityCategory.COURS ||
            activity.isLockedCourse ||
            activity.id == "act-reveil"
        ) {
            alarmManager.cancel(pending)
            return false
        }

        val parts = activity.startTime.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: return false
        val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val repeatDays = activity.repeatDaysSet()

        var candidate: LocalDateTime? = null
        for (offset in 0..7) {
            val d = now.toLocalDate().plusDays(offset.toLong())
            if (d.dayOfWeek.value !in repeatDays) continue
            val dt = d.atTime(hour, min)
            if (dt.isAfter(now.plusSeconds(5)) &&
                !CourseModeGuard.overlapsCourseWindow(d.dayOfWeek.value, activity.startTime, activity.endTime, courseConfig)
            ) {
                candidate = dt
                break
            }
        }

        val targetTime = candidate ?: run {
            alarmManager.cancel(pending)
            return false
        }

        val triggerMillis = targetTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
        return true
    }

    fun scheduleSnooze(
        context: Context,
        minutes: Int,
        activityId: String?,
        isWakeAlarm: Boolean
    ) {
        if (!canScheduleExactAlarms(context)) return
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val triggerMillis = System.currentTimeMillis() + minutes * 60_000L
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = if (isWakeAlarm) AlarmTriggerReceiver.ACTION_WAKE_ALARM else AlarmTriggerReceiver.ACTION_ACTIVITY_REMINDER
            putExtra("extra_activity_id", activityId)
            putExtra("extra_is_wake", isWakeAlarm)
            putExtra("extra_is_snooze", true)
        }
        val reqCode = if (isWakeAlarm) WAKE_ALARM_REQUEST_CODE + 1 else 75000
        val pending = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
    }

    fun cancelTodayAndReschedule(context: Context, dao: MyDayDao, today: LocalDate) {
        // Triggered on daily rollover or manual reset
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            rescheduleAll(context, dao)
        }
    }
}
