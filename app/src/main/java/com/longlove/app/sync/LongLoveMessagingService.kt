package com.longlove.app.sync

import android.Manifest
import android.content.pm.PackageManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.longlove.app.MainActivity
import com.longlove.app.R
import com.longlove.app.data.FirebaseRepository
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class LongLoveMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        WidgetSyncWorker.enqueueTokenSync(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val uid = FirebaseRepository.currentUser(applicationContext)?.uid ?: return
        val data = message.data
        val recipientUid = data["recipientUid"]
        if (recipientUid != null && recipientUid != uid) return

        if (data["type"] != "new_moment") {
            WidgetSyncWorker.enqueueOneTime(applicationContext, expedited = true)
            return
        }
        val momentId = data["momentId"].orEmpty()
        val senderName = data["senderName"].orEmpty().ifBlank { "Friend" }
        val caption = data["caption"].orEmpty()
        // Notify and queue durable work before doing any network/image work.
        // Android gives message callbacks only a short execution window.
        if (recipientUid == uid) showMomentNotification(senderName, caption)
        WidgetSyncWorker.enqueueOneTime(
            applicationContext,
            expedited = true,
            momentId = momentId
        )
        if (momentId.isNotBlank()) runCatching {
            runBlocking {
                withTimeoutOrNull(IMMEDIATE_REFRESH_TIMEOUT_MS) {
                    WidgetUpdater.refreshFromMomentId(applicationContext, momentId)
                }
            }
        }
    }

    private fun showMomentNotification(senderName: String, caption: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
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
        private const val IMMEDIATE_REFRESH_TIMEOUT_MS = 6_000L
    }
}

