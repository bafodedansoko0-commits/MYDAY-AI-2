package com.mydayai.app.domain

import com.mydayai.app.data.local.ActivityCategory
import com.mydayai.app.data.local.ActivityEntity
import com.mydayai.app.data.local.CourseConfigEntity
import java.time.LocalDateTime

object CourseModeGuard {

    fun toMinutes(hhmm: String): Int {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return h * 60 + m
    }

    fun minutesToTime(totalMinutes: Int): String {
        val clamped = ((totalMinutes % 1440) + 1440) % 1440
        val h = clamped / 60
        val m = clamped % 60
        return "%02d:%02d".format(h, m)
    }

    fun getCourseWindowForDay(
        isoDayOfWeek: Int,
        config: CourseConfigEntity
    ): Pair<Int, Int>? {
        if (!config.enabled || config.vacationMode) return null
        return when (isoDayOfWeek) {
            in 1..5 -> toMinutes(config.weekdayStart) to toMinutes(config.weekdayEnd)
            6 -> if (config.saturdayEnabled) {
                toMinutes(config.saturdayStart) to toMinutes(config.saturdayEnd)
            } else null
            7 -> if (config.sundayEnabled) {
                toMinutes(config.weekdayStart) to toMinutes(config.weekdayEnd)
            } else null
            else -> null
        }
    }

    fun isCourseModeActive(
        now: LocalDateTime,
        config: CourseConfigEntity
    ): Boolean {
        val window = getCourseWindowForDay(now.dayOfWeek.value, config) ?: return false
        val currentMin = now.hour * 60 + now.minute
        return currentMin in window.first until window.second
    }

    fun overlapsCourseWindow(
        isoDayOfWeek: Int,
        startTime: String,
        endTime: String,
        config: CourseConfigEntity
    ): Boolean {
        val window = getCourseWindowForDay(isoDayOfWeek, config) ?: return false
        val s = toMinutes(startTime)
        val e = toMinutes(endTime)
        return s < window.second && e > window.first
    }

    fun shouldBlockPersonalActivity(
        activity: ActivityEntity,
        now: LocalDateTime,
        config: CourseConfigEntity
    ): Boolean {
        if (activity.category == ActivityCategory.COURS || activity.isLockedCourse) {
            return false
        }
        return isCourseModeActive(now, config)
    }
}
