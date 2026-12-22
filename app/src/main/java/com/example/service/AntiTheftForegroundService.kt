package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.SentinelleApp
import com.example.data.db.AlertEntity
import com.example.data.model.AlertEventType
import com.example.data.model.AlertStatus
import com.example.security.CameraCaptureEngine
import com.example.security.LocationHelper
import com.example.security.NotificationHelper
import com.example.security.PermissionHelper
import com.example.security.SimInfoHelper
import com.example.security.WorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Android 14/15 compliant Foreground Service that runs the real evidence capture pipeline:
 * 1) GPS single-shot fix
 * 2) Authorized SIM metadata snapshot
 * 3) CameraX front photo burst, 20s front video (+audio), rear photo + thumbnail
 * 4) Room DB save (auto-pruned to maxAlerts)
 * 5) False-alert cancellation delay (for failed unlock) -> WorkManager SMTP email
 */
class AntiTheftForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_TRIGGER_EVENT
        val app = applicationContext as SentinelleApp

        if (action == ACTION_CANCEL_PENDING) {
            serviceScope.launch {
                val settings = app.settingsRepository.currentSettings()
                val pending = app.alertRepository.getPendingDelayAlerts()
                pending.forEach { WorkScheduler.cancelDelayedFinalize(app, it.id) }
                app.alertRepository.markDelayCancelled(settings.keepCancelledEvidence)
                app.notificationHelper.dismissDelayNotification()
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }

        val eventType = AlertEventType.fromCode(
            intent?.getStringExtra(EXTRA_EVENT_TYPE) ?: AlertEventType.MANUAL_TEST.code
        )
        val fromForegroundUi = intent?.getBooleanExtra(EXTRA_FROM_FOREGROUND_UI, false) ?: false

        val promoted = promoteToForeground(app, eventType, "Initialisation de la capture de sécurité…")
        if (!promoted && !fromForegroundUi) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        serviceScope.launch {
            val wakeLock = acquireShortWakeLock()
            try {
                runCapturePipeline(app, eventType, fromForegroundUi, promoted)
            } finally {
                runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteToForeground(
        app: SentinelleApp,
        eventType: AlertEventType,
        text: String
    ): Boolean {
        val notification = app.notificationHelper.buildCaptureNotification(text)
        return runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                var type = 0
                if (PermissionHelper.hasCamera(this)) {
                    type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                }
                if (PermissionHelper.hasAudio(this)) {
                    type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                }
                if (PermissionHelper.hasAnyLocation(this)) {
                    type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                }
                if (type == 0) {
                    return false
                }
                type
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NotificationHelper.NOTIF_ID_CAPTURE,
                notification,
                fgsType
            )
            true
        }.getOrDefault(false)
    }

    private suspend fun runCapturePipeline(
        app: SentinelleApp,
        eventType: AlertEventType,
        fromForegroundUi: Boolean,
        isForeground: Boolean
    ) {
        val settings = app.settingsRepository.currentSettings()
        if (!settings.protectionEnabled && eventType != AlertEventType.MANUAL_TEST) {
            return
        }

        val now = System.currentTimeMillis()
        val uniqueKey = "${eventType.code}_${UUID.randomUUID().toString().take(8)}"
        val notes = mutableListOf<String>()

        if (eventType == AlertEventType.DEVICE_BOOT) {
            notes.add("Déclenché après redémarrage de l'appareil.")
        }

        // Insert initial record so UI immediately shows CAPTURING
        val initialId = app.alertRepository.insertAndPrune(
            AlertEntity(
                eventType = eventType.code,
                status = AlertStatus.CAPTURING.code,
                timestampMillis = now,
                uniqueKey = uniqueKey
            ),
            settings.maxAlertsStored
        )

        // 1. SIM snapshot
        val sim = SimInfoHelper.readSnapshot(this)

        if (!isForeground) {
            notes.add("Autorisations caméra/micro/GPS absentes : capture média ignorée.")
        }

        // 2. Single-shot GPS location
        val location = if (settings.locationEnabled && isForeground) {
            updateNotification(app, "Récupération de la position GPS…")
            val loc = LocationHelper.fetchSingleLocation(this)
            if (loc == null) {
                notes.add(
                    if (!PermissionHelper.hasAnyLocation(this)) {
                        "Localisation : autorisation non accordée."
                    } else {
                        "Localisation : aucun signal GPS ni dernière position connue disponible."
                    }
                )
            }
            loc
        } else if (!settings.locationEnabled) {
            notes.add("Localisation désactivée dans les réglages.")
            null
        } else {
            null
        }

        // 3. Camera / Video capture (for failed unlock, SIM change, or manual test)
        val shouldCaptureMedia = isForeground && (eventType != AlertEventType.DEVICE_BOOT || fromForegroundUi)
        val captureResult = if (shouldCaptureMedia && (settings.frontCameraEnabled || settings.rearCameraEnabled || settings.videoEnabled)) {
            CameraCaptureEngine.captureEvidence(
                context = this,
                outputDir = app.alertRepository.evidenceDirectory(),
                settings = settings,
                capturePrefix = "alert_$initialId",
                onStatus = { status -> updateNotification(app, status) }
            )
        } else {
            null
        }
        captureResult?.diagnostics?.let { notes.addAll(it) }

        val finalStatus = when {
            eventType == AlertEventType.FAILED_UNLOCK && settings.falseAlertDelaySeconds > 0 ->
                AlertStatus.PENDING_DELAY
            settings.emailAlertsEnabled && settings.recipientEmail.isNotBlank() ->
                AlertStatus.PENDING_OFFLINE
            else ->
                AlertStatus.LOCAL_ONLY
        }

        if (finalStatus == AlertStatus.LOCAL_ONLY && !settings.emailAlertsEnabled) {
            notes.add("Alertes e-mail désactivées : preuve conservée localement.")
        } else if (finalStatus == AlertStatus.LOCAL_ONLY && settings.recipientEmail.isBlank()) {
            notes.add("Aucune adresse e-mail destinataire configurée.")
        }

        val updated = AlertEntity(
            id = initialId,
            eventType = eventType.code,
            status = finalStatus.code,
            timestampMillis = now,
            frontPhotoPath = captureResult?.frontPhotoPath,
            extraFrontPhotoPath = captureResult?.extraFrontPhotoPath,
            rearPhotoPath = captureResult?.rearPhotoPath,
            videoPath = captureResult?.videoPath,
            videoThumbnailPath = captureResult?.videoThumbnailPath,
            videoDurationSeconds = captureResult?.recordedDurationSeconds ?: 0,
            audioIncluded = captureResult?.audioIncluded ?: false,
            latitude = location?.latitude,
            longitude = location?.longitude,
            accuracyMeters = location?.accuracyMeters,
            locationTimestampMillis = location?.timestampMillis,
            locationSource = location?.source,
            mapsUrl = location?.mapsUrl,
            simCarrier = sim.carrierName,
            simCountryIso = sim.countryIso,
            simDetails = sim.detailsText,
            diagnosticNote = notes.takeIf { it.isNotEmpty() }?.joinToString("\n"),
            uniqueKey = uniqueKey
        )
        app.alertRepository.update(updated)

        when (finalStatus) {
            AlertStatus.PENDING_DELAY -> {
                app.notificationHelper.showCancelableDelayNotification(settings.falseAlertDelaySeconds)
                WorkScheduler.scheduleDelayedFinalize(app, initialId, settings.falseAlertDelaySeconds)
            }
            AlertStatus.PENDING_OFFLINE -> {
                WorkScheduler.enqueueAlertEmail(app, initialId)
            }
            else -> Unit
        }
    }

    private fun updateNotification(app: SentinelleApp, text: String) {
        val manager = getSystemService(android.app.NotificationManager::class.java)
        manager?.notify(
            NotificationHelper.NOTIF_ID_CAPTURE,
            app.notificationHelper.buildCaptureNotification(text)
        )
    }

    private fun acquireShortWakeLock(): PowerManager.WakeLock? {
        val pm = getSystemService(PowerManager::class.java) ?: return null
        return runCatching {
            pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sentinelle:capture")
                .apply { acquire(45_000L) }
        }.getOrNull()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_TRIGGER_EVENT = "com.example.action.TRIGGER_EVENT"
        const val ACTION_CANCEL_PENDING = "com.example.action.CANCEL_PENDING"
        const val EXTRA_EVENT_TYPE = "extra_event_type"
        const val EXTRA_FROM_FOREGROUND_UI = "extra_from_foreground_ui"

        fun startForEvent(
            context: Context,
            eventType: AlertEventType,
            fromForegroundUi: Boolean = false
        ): Boolean {
            val intent = Intent(context, AntiTheftForegroundService::class.java).apply {
                action = ACTION_TRIGGER_EVENT
                putExtra(EXTRA_EVENT_TYPE, eventType.code)
                putExtra(EXTRA_FROM_FOREGROUND_UI, fromForegroundUi)
            }
            return runCatching {
                val canPromote = PermissionHelper.hasCamera(context) ||
                    PermissionHelper.hasAudio(context) ||
                    PermissionHelper.hasAnyLocation(context)
                if (canPromote) {
                    ContextCompat.startForegroundService(context, intent)
                } else if (fromForegroundUi) {
                    context.startService(intent)
                } else {
                    return false
                }
                true
            }.getOrDefault(false)
        }

        fun cancelPendingAlerts(context: Context) {
            val intent = Intent(context, AntiTheftForegroundService::class.java).apply {
                action = ACTION_CANCEL_PENDING
            }
            runCatching { context.startService(intent) }
        }
    }
}
