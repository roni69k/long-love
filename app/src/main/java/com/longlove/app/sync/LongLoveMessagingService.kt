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

class LongLoveMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        WidgetSyncWorker.enqueueOneTime(applicationContext)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val uid = FirebaseRepository.currentUser(applicationContext)?.uid ?: return
        val data = message.data
        val recipientUid = data["recipientUid"]
        if (recipientUid != null && recipientUid != uid) return

        // WorkManager survives the service callback/process ending and fetches
        // the photo using the current account's Firestore permissions.
        WidgetSyncWorker.enqueueOneTime(applicationContext, expedited = true)
        if (data["type"] != "new_moment") {
            return
        }
        val senderName = data["senderName"].orEmpty().ifBlank { "Friend" }
        val caption = data["caption"].orEmpty()
        // Legacy pushes do not identify the recipient account. Sync them, but
        // do not display potentially private text left over from another login.
        if (recipientUid == uid) showMomentNotification(senderName, caption)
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
    }
}

