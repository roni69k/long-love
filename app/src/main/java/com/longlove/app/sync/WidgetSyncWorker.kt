package com.longlove.app.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.longlove.app.data.FirebaseRepository
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

class WidgetSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val suppliedToken = inputData.getString(KEY_FCM_TOKEN).orEmpty()
            if (suppliedToken.isNotBlank()) {
                FirebaseRepository.currentUser(applicationContext)?.uid?.let { uid ->
                    FirebaseRepository.saveFcmToken(uid, suppliedToken)
                }
                return@runCatching Result.success()
            }
            val momentId = inputData.getString(KEY_MOMENT_ID).orEmpty()
            if (momentId.isBlank() || !WidgetUpdater.refreshFromMomentId(applicationContext, momentId)) {
                WidgetUpdater.refreshFromRemote(applicationContext)
            }
            if (FirebaseRepository.currentUser(applicationContext) != null) {
                FirebaseRepository.syncFcmToken()
            }
            Result.success()
        }.getOrElse {
            if (it is CancellationException) throw it
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val UNIQUE_ONE_TIME = "longlove_widget_sync_now"
        private const val UNIQUE_PERIODIC = "longlove_widget_sync_periodic"
        private const val UNIQUE_TOKEN = "longlove_fcm_token_sync"
        private const val KEY_MOMENT_ID = "moment_id"
        private const val KEY_FCM_TOKEN = "fcm_token"

        fun enqueueOneTime(
            context: Context,
            expedited: Boolean = false,
            momentId: String = ""
        ) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val builder = OneTimeWorkRequestBuilder<WidgetSyncWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(KEY_MOMENT_ID to momentId))

            if (expedited) {
                builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(
                    if (momentId.isBlank()) UNIQUE_ONE_TIME else "$UNIQUE_ONE_TIME:$momentId",
                    ExistingWorkPolicy.KEEP,
                    builder.build()
                )
        }

        fun enqueueTokenSync(context: Context, token: String) {
            val request = OneTimeWorkRequestBuilder<WidgetSyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setInputData(workDataOf(KEY_FCM_TOKEN to token))
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_TOKEN, ExistingWorkPolicy.REPLACE, request)
        }

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<WidgetSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    UNIQUE_PERIODIC,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
        }
    }
}

