package com.longlove.app.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.longlove.app.MainActivity
import com.longlove.app.R
import com.longlove.app.data.FirebaseRepository
import com.longlove.app.model.Moment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LongLoveMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = FirebaseRepository.currentUser(applicationContext)?.uid ?: return
        serviceScope.launch {
            runCatching { FirebaseRepository.saveFcmToken(uid, token) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        if (data["type"] != "new_moment") {
            WidgetSyncWorker.enqueueOneTime(applicationContext, expedited = true)
            return
        }

        val momentId = data["momentId"].orEmpty()
        val imageUrl = data["imageUrl"].orEmpty()
        val senderName = data["senderName"].orEmpty().ifBlank { "Friend" }
        val caption = data["caption"].orEmpty()
        val createdAt = data["createdAt"]?.toLongOrNull() ?: System.currentTimeMillis()

        if (momentId.isNotBlank() && imageUrl.isNotBlank()) {
            val moment = Moment(
                id = momentId,
                senderName = senderName,
                imageUrl = imageUrl,
                caption = caption,
                createdAt = createdAt
            )
            serviceScope.launch {
                runCatching {
                    WidgetUpdater.updateFromMoment(applicationContext, moment)
                }.onFailure {
                    WidgetSyncWorker.enqueueOneTime(applicationContext, expedited = true)
                }
            }
        } else {
            WidgetSyncWorker.enqueueOneTime(applicationContext, expedited = true)
        }

        showMomentNotification(senderName, caption)
    }

    private fun showMomentNotification(senderName: String, caption: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "New Moments",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when a friend sends a new photo to your widget."
            }
            manager.createNotificationChannel(channel)
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = if (caption.isNotBlank()) caption else "Sent a new photo to your home screen!"
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("New photo from $senderName")
            .setContentText(bodyText)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val CHANNEL_ID = "longlove_moments"
        private const val NOTIFICATION_ID = 2026
    }
}

