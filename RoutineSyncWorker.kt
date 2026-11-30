package com.mydayai.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mydayai.app.alarm.ExactAlarmScheduler
import com.mydayai.app.data.local.MyDayDatabase
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class RoutineSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val dao = MyDayDatabase.getInstance(applicationContext).dao()
        MyDayDatabase.ensureSeeded(dao)

        val today = LocalDate.now().toString()
        val settings = dao.getSettings()
        if (settings != null && settings.lastActiveDate != today) {
            dao.resetDailyStatuses()
            dao.saveSettings(settings.copy(lastActiveDate = today))
        }

        // Purge duplicate guards older than 48 hours
        val cutoff = System.currentTimeMillis() - 48 * 3600_000L
        dao.purgeOldTriggerGuards(cutoff)

        // Ensure upcoming exact alarms remain registered
        ExactAlarmScheduler.rescheduleAll(applicationContext, dao)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "MyDayRoutineSyncWork"

        fun schedulePeriodic(context: Context) {
            val req = PeriodicWorkRequestBuilder<RoutineSyncWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
