package com.mydayai.app.domain

import com.mydayai.app.data.local.ActivityCategory
import com.mydayai.app.data.local.ActivityEntity
import com.mydayai.app.data.local.ActivityPriority
import com.mydayai.app.data.local.ActivityStatus
import com.mydayai.app.data.local.CourseConfigEntity
import com.mydayai.app.data.local.HabitRecordEntity

data class ScheduleConflict(
    val message: String,
    val activityIds: List<String>
)

data class RescheduleChange(
    val activityId: String,
    val activityName: String,
    val oldStart: String,
    val oldEnd: String,
    val newStart: String,
    val newEnd: String,
    val reason: String
)

data class RescheduleProposal(
    val summary: String,
    val changes: List<RescheduleChange>
)

object ScheduleIntelligenceEngine {

    fun detectConflictsForDay(
        activities: List<ActivityEntity>,
        isoDayOfWeek: Int,
        courseConfig: CourseConfigEntity
    ): List<ScheduleConflict> {
        val dayList = activities
            .filter { isoDayOfWeek in it.repeatDaysSet() }
            .sortedBy { CourseModeGuard.toMinutes(it.startTime) }

        val conflicts = mutableListOf<ScheduleConflict>()
        val courseWindow = CourseModeGuard.getCourseWindowForDay(isoDayOfWeek, courseConfig)

        if (courseWindow != null) {
            for (act in dayList) {
                if (act.category == ActivityCategory.COURS || act.isLockedCourse) continue
                if (CourseModeGuard.overlapsCourseWindow(isoDayOfWeek, act.startTime, act.endTime, courseConfig)) {
                    conflicts.add(
                        ScheduleConflict(
                            message = "« ${act.name} » empiète sur les heures de cours protégées.",
                            activityIds = listOf(act.id)
                        )
                    )
                }
            }
        }

        for (i in dayList.indices) {
            for (j in i + 1 until dayList.size) {
                val a = dayList[i]
                val b = dayList[j]
                val s1 = CourseModeGuard.toMinutes(a.startTime)
                val e1 = CourseModeGuard.toMinutes(a.endTime)
                val s2 = CourseModeGuard.toMinutes(b.startTime)
                val e2 = CourseModeGuard.toMinutes(b.endTime)
                if (s1 < e2 && e1 > s2) {
                    conflicts.add(
                        ScheduleConflict(
                            message = "Conflit entre « ${a.name} » et « ${b.name} ».",
                            activityIds = listOf(a.id, b.id)
                        )
                    )
                }
            }
        }
        return conflicts
    }

    fun proposeDelayAdaptation(
        activities: List<ActivityEntity>,
        delayedActivityId: String,
        delayMinutes: Int,
        isoDayOfWeek: Int,
        courseConfig: CourseConfigEntity
    ): RescheduleProposal? {
        val dayList = activities
            .filter { isoDayOfWeek in it.repeatDaysSet() }
            .sortedBy { CourseModeGuard.toMinutes(it.startTime) }

        val idx = dayList.indexOfFirst { it.id == delayedActivityId }
        if (idx == -1) return null

        val target = dayList[idx]
        val courseWindow = CourseModeGuard.getCourseWindowForDay(isoDayOfWeek, courseConfig)
        val changes = mutableListOf<RescheduleChange>()

        var cursorMin = CourseModeGuard.toMinutes(target.startTime) + delayMinutes
        val newTargetEnd = cursorMin + target.durationMinutes
        changes.add(
            RescheduleChange(
                activityId = target.id,
                activityName = target.name,
                oldStart = target.startTime,
                oldEnd = target.endTime,
                newStart = CourseModeGuard.minutesToTime(cursorMin),
                newEnd = CourseModeGuard.minutesToTime(newTargetEnd),
                reason = "Reportée de $delayMinutes min"
            )
        )
        cursorMin = newTargetEnd

        for (i in idx + 1 until dayList.size) {
            val next = dayList[i]
            if (next.status == ActivityStatus.TERMINEE) continue
            if (next.isLockedCourse || next.category == ActivityCategory.COURS) {
                val clsEnd = CourseModeGuard.toMinutes(next.endTime)
                if (cursorMin < clsEnd) cursorMin = clsEnd
                continue
            }

            val origStart = CourseModeGuard.toMinutes(next.startTime)
            if (cursorMin <= origStart) break

            var proposedStart = cursorMin
            var proposedDuration = next.durationMinutes
            var reason = "Décalage pour éviter le chevauchement"

            if (next.priority == ActivityPriority.BASSE && next.durationMinutes >= 20) {
                proposedDuration = (next.durationMinutes - 5).coerceAtLeast(10)
                reason = "Durée optimisée pour rattraper le retard"
            }

            var proposedEnd = proposedStart + proposedDuration
            if (courseWindow != null && proposedStart < courseWindow.second && proposedEnd > courseWindow.first) {
                proposedStart = courseWindow.second
                proposedEnd = proposedStart + proposedDuration
                reason = "Reportée après la fin des cours (${CourseModeGuard.minutesToTime(courseWindow.second)})"
            }

            if (proposedStart >= 22 * 60 + 30) break

            changes.add(
                RescheduleChange(
                    activityId = next.id,
                    activityName = next.name,
                    oldStart = next.startTime,
                    oldEnd = next.endTime,
                    newStart = CourseModeGuard.minutesToTime(proposedStart),
                    newEnd = CourseModeGuard.minutesToTime(proposedEnd),
                    reason = reason
                )
            )
            cursorMin = proposedEnd
        }

        return RescheduleProposal(
            summary = "Adaptation proposée pour ${changes.size} activité(s) sans modifier les cours.",
            changes = changes
        )
    }

    fun buildHabitRecommendations(habits: List<HabitRecordEntity>): List<String> {
        return habits.mapNotNull { h ->
            when {
                h.samples >= 2 && h.avgActualDuration - h.plannedDuration >= 5f ->
                    "« ${h.activityName} » dure en moyenne ${h.avgActualDuration.toInt()} min au lieu de ${h.plannedDuration} min."
                h.samples >= 2 && h.plannedDuration - h.avgActualDuration >= 5f ->
                    "Tu termines souvent « ${h.activityName} » en ${h.avgActualDuration.toInt()} min (${h.plannedDuration} min prévues)."
                else -> null
            }
        }
    }
}
