package com.mydayai.app

import com.mydayai.app.data.local.*
import com.mydayai.app.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class MyDayEngineTest {

    @Test
    fun courseModeBlocksPersonalTasksOnWeekdaysAndSaturday() {
        val cfg = CourseConfigEntity()
        val mondayClass = LocalDateTime.of(2026, 11, 30, 10, 15) // Monday 10:15
        val saturdayClass = LocalDateTime.of(2026, 12, 5, 13, 0) // Saturday 13:00
        val saturdayAfter = LocalDateTime.of(2026, 12, 5, 14, 35) // Saturday 14:35
        val sundayMorning = LocalDateTime.of(2026, 12, 6, 10, 0) // Sunday 10:00

        assertTrue(CourseModeGuard.isCourseModeActive(mondayClass, cfg))
        assertTrue(CourseModeGuard.isCourseModeActive(saturdayClass, cfg))
        assertFalse(CourseModeGuard.isCourseModeActive(saturdayAfter, cfg))
        assertFalse(CourseModeGuard.isCourseModeActive(sundayMorning, cfg))
    }

    @Test
    fun sleepModeSilencesNonEssentialRemindersAfter2200() {
        val sleepCfg = SleepConfigEntity()
        assertTrue(SleepModeGuard.shouldSilenceActivity("act-revisions", LocalTime.of(22, 30), sleepCfg))
        assertFalse(SleepModeGuard.shouldSilenceActivity("act-reveil", LocalTime.of(5, 59), sleepCfg))
        assertFalse(SleepModeGuard.shouldSilenceActivity("act-coucher", LocalTime.of(22, 0), sleepCfg))
    }

    @Test
    fun delayProposalNeverModifiesCourseHours() {
        val activities = MyDayDatabase.defaultActivities()
        val cfg = CourseConfigEntity()
        val proposal = ScheduleIntelligenceEngine.proposeDelayAdaptation(
            activities = activities,
            delayedActivityId = "act-depart-ecole",
            delayMinutes = 20,
            isoDayOfWeek = 1,
            courseConfig = cfg
        )
        assertNotNull(proposal)
        assertTrue(proposal!!.changes.none { it.activityId == "act-cours-semaine" })
    }
}
