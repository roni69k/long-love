package com.longlove.app.sync

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.longlove.app.data.FirebaseRepository
import com.longlove.app.model.Moment
import com.longlove.app.widget.LongLoveWidget

object WidgetUpdater {

    suspend fun updateFromMoment(context: Context, moment: Moment) {
        val appContext = context.applicationContext
        val changed = WidgetStorage.cacheMomentForWidget(appContext, moment)
        if (changed || WidgetStorage.loadSnapshot(appContext).hasPhoto) {
            LongLoveWidget().updateAll(appContext)
        }
    }

    suspend fun refreshFromRemote(context: Context) {
        val appContext = context.applicationContext
        val latest = FirebaseRepository.fetchLatestMomentForWidget(appContext)
        if (latest != null) {
            WidgetStorage.cacheMomentForWidget(appContext, latest)
        }
        LongLoveWidget().updateAll(appContext)
    }
}

