package com.example.security

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object WorkScheduler {

    const val KEY_ALERT_ID = "alert_id"

    fun scheduleDelayedFinalize(context: Context, alertId: Long, delaySeconds: Int) {
        val request = OneTimeWorkRequestBuilder<FinalizeDelayedAlertWorker>()
            .setInputData(workDataOf(KEY_ALERT_ID to alertId))
            .setInitialDelay(delaySeconds.coerceAtLeast(0).toLong(), TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "finalize_alert_$alertId",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelDelayedFinalize(context: Context, alertId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("finalize_alert_$alertId")
    }

    fun enqueueAlertEmail(context: Context, alertId: Long) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SendAlertWorker>()
            .setInputData(workDataOf(KEY_ALERT_ID to alertId))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "send_alert_email_$alertId",
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun enqueuePendingEmailsSweep(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SendAlertWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "send_pending_sweep",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
