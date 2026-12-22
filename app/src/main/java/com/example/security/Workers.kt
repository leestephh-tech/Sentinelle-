package com.example.security

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.SentinelleApp
import com.example.data.model.AlertStatus

/**
 * Fires after the false-alert grace delay (default 10s).
 * If the owner unlocked the phone before it fired, the alert is already cancelled/deleted.
 */
class FinalizeDelayedAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SentinelleApp
        val alertId = inputData.getLong(WorkScheduler.KEY_ALERT_ID, -1L)
        if (alertId <= 0L) return Result.success()

        app.notificationHelper.dismissDelayNotification()

        val alert = app.alertRepository.getById(alertId) ?: return Result.success()
        if (alert.parsedStatus != AlertStatus.PENDING_DELAY) {
            return Result.success()
        }

        val settings = app.settingsRepository.currentSettings()
        if (settings.emailAlertsEnabled && settings.recipientEmail.isNotBlank()) {
            app.alertRepository.update(alert.copy(status = AlertStatus.PENDING_OFFLINE.code))
            WorkScheduler.enqueueAlertEmail(applicationContext, alert.id)
        } else {
            app.alertRepository.update(
                alert.copy(
                    status = AlertStatus.LOCAL_ONLY.code,
                    diagnosticNote = appendNote(
                        alert.diagnosticNote,
                        "E-mail non envoyé : alertes e-mail désactivées ou destinataire non configuré."
                    )
                )
            )
        }
        return Result.success()
    }
}

/**
 * Sends one specific alert or sweeps all pending offline alerts via real SMTP over TLS/STARTTLS.
 * Deduplicates sends by checking status and sentAtMillis before opening a socket.
 */
class SendAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SentinelleApp
        val settings = app.settingsRepository.currentSettings()
        if (!settings.emailAlertsEnabled) return Result.success()

        val password = app.credentialStore.getSmtpPassword()
        val configError = SmtpEmailSender.validateConfig(settings, password)
        if (configError != null) {
            val targetId = inputData.getLong(WorkScheduler.KEY_ALERT_ID, -1L)
            if (targetId > 0L) {
                app.alertRepository.getById(targetId)?.let { alert ->
                    app.alertRepository.update(
                        alert.copy(
                            status = AlertStatus.FAILED_SEND.code,
                            lastSendError = configError
                        )
                    )
                }
            }
            return Result.failure()
        }

        val targetId = inputData.getLong(WorkScheduler.KEY_ALERT_ID, -1L)
        val targets = if (targetId > 0L) {
            listOfNotNull(app.alertRepository.getById(targetId))
        } else {
            app.alertRepository.getPendingForSend()
        }

        var shouldRetry = false
        for (alert in targets) {
            // Idempotency guard against duplicate emails
            if (alert.sentAtMillis != null || alert.parsedStatus == AlertStatus.SENT) continue
            if (alert.parsedStatus == AlertStatus.CANCELLED_OWNER) continue

            app.alertRepository.update(
                alert.copy(
                    status = AlertStatus.SENDING.code,
                    sendAttempts = alert.sendAttempts + 1
                )
            )

            when (val res = SmtpEmailSender.sendAlertEmail(alert, settings, password)) {
                is EmailSendResult.Success -> {
                    app.alertRepository.update(
                        alert.copy(
                            status = AlertStatus.SENT.code,
                            sendAttempts = alert.sendAttempts + 1,
                            sentAtMillis = System.currentTimeMillis(),
                            lastSendError = null
                        )
                    )
                }
                is EmailSendResult.Failure -> {
                    val transient = res.reason.contains("timeout", ignoreCase = true) ||
                        res.reason.contains("Unable to resolve", ignoreCase = true) ||
                        res.reason.contains("interrompue", ignoreCase = true) ||
                        res.reason.contains("Network", ignoreCase = true) ||
                        res.reason.contains("Connection", ignoreCase = true)
                    app.alertRepository.update(
                        alert.copy(
                            status = if (transient) AlertStatus.PENDING_OFFLINE.code else AlertStatus.FAILED_SEND.code,
                            sendAttempts = alert.sendAttempts + 1,
                            lastSendError = res.reason
                        )
                    )
                    if (transient && runAttemptCount < 4) {
                        shouldRetry = true
                    }
                }
            }
        }
        return if (shouldRetry) Result.retry() else Result.success()
    }
}

private fun appendNote(existing: String?, extra: String): String =
    if (existing.isNullOrBlank()) extra else "$existing\n$extra"
