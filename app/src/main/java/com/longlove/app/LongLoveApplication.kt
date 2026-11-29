package com.longlove.app

import android.app.Application
import com.longlove.app.sync.WidgetSyncWorker

class LongLoveApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        WidgetSyncWorker.schedulePeriodic(this)
    }
}

