package com.longlove.app.sync

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.longlove.app.data.FirebaseRepository
import com.longlove.app.model.Moment
import com.longlove.app.widget.LongLoveWidget

object WidgetUpdater {

    suspend fun updateFromMoment(
        context: Context,
        moment: Moment,
        allowOlder: Boolean = false
    ) {
        val appContext = context.applicationContext
        val uid = FirebaseRepository.currentUser(appContext)?.uid ?: return
        if (uid !in moment.participantIds) return
        val changed = WidgetStorage.cacheMomentForWidget(appContext, moment, allowOlder)
        if (changed || WidgetStorage.loadSnapshot(appContext).hasPhoto) {
            LongLoveWidget().updateAll(appContext)
        }
    }

    suspend fun refreshFromRemote(context: Context) {
        val appContext = context.applicationContext
        val uid = FirebaseRepository.currentUser(appContext)?.uid
        if (uid == null) {
            WidgetStorage.clear(appContext)
            redraw(appContext)
            return
        }
        val latest = FirebaseRepository.fetchLatestMomentForWidget(appContext)
        if (FirebaseRepository.currentUser(appContext)?.uid != uid) return
        if (latest != null) {
            WidgetStorage.cacheMomentForWidget(appContext, latest)
        }
        LongLoveWidget().updateAll(appContext)
    }

    suspend fun refreshFromMomentId(context: Context, momentId: String): Boolean {
        val appContext = context.applicationContext
        val moment = FirebaseRepository.fetchMomentById(appContext, momentId) ?: return false
        updateFromMoment(appContext, moment)
        return true
    }

    suspend fun redraw(context: Context) {
        LongLoveWidget().updateAll(context.applicationContext)
    }
}

