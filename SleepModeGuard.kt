package com.mydayai.app.domain

import com.mydayai.app.data.local.SleepConfigEntity
import java.time.LocalTime

object SleepModeGuard {

    fun isSleepModeActive(now: LocalTime, config: SleepConfigEntity): Boolean {
        if (!config.enabled) return false
        val nowMin = now.hour * 60 + now.minute
        val bedMin = CourseModeGuard.toMinutes(config.bedtime)
        val wakeMin = CourseModeGuard.toMinutes(config.wakeTime)
        return if (bedMin > wakeMin) {
            nowMin >= bedMin || nowMin < wakeMin
        } else {
            nowMin in bedMin until wakeMin
        }
    }

    fun shouldSilenceActivity(
        activityId: String,
        now: LocalTime,
        config: SleepConfigEntity
    ): Boolean {
        if (!isSleepModeActive(now, config) || !config.silentModeEnabled) return false
        return activityId != "act-coucher" && activityId != "act-reveil"
    }
}
