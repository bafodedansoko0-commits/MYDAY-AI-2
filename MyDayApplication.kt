package com.mydayai.app

import android.app.Application
import com.mydayai.app.alarm.ExactAlarmScheduler
import com.mydayai.app.alarm.NotificationHelper
import com.mydayai.app.data.local.MyDayDatabase
import com.mydayai.app.worker.RoutineSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MyDayApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        RoutineSyncWorker.schedulePeriodic(this)
        CoroutineScope(Dispatchers.IO).launch {
            val dao = MyDayDatabase.getInstance(this@MyDayApplication).dao()
            MyDayDatabase.ensureSeeded(dao)
            ExactAlarmScheduler.rescheduleAll(this@MyDayApplication, dao)
        }
    }
}
