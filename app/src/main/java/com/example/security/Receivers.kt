package com.example.security

import android.app.admin.DeviceAdminReceiver
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.UserHandle
import android.os.UserManager
import com.example.R
import com.example.SentinelleApp
import com.example.data.model.AlertEventType
import com.example.service.AntiTheftForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Official Android DeviceAdminReceiver detecting failed PIN, password, and pattern attempts
 * on the native lock screen without ever replacing it.
 */
class SentinelleDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        val app = context.applicationContext as? SentinelleApp ?: return
        app.notificationHelper.showAlertNotification(
            NotificationHelper.NOTIF_ID_STATUS,
            "Protection administrateur active",
            "Sentinelle peut désormais détecter les échecs de code PIN, mot de passe et schéma."
        )
    }

    override fun onPasswordFailed(context: Context, intent: Intent, user: UserHandle) {
        super.onPasswordFailed(context, intent, user)
        AntiTheftForegroundService.startForEvent(context, AlertEventType.FAILED_UNLOCK)
    }

    override fun onPasswordSucceeded(context: Context, intent: Intent, user: UserHandle) {
        super.onPasswordSucceeded(context, intent, user)
        AntiTheftForegroundService.cancelPendingAlerts(context)
    }
}

/**
 * Detects device boot / reboot including Direct Boot (LOCKED_BOOT_COMPLETED).
 * Stores a minimal boot marker in Device Protected Storage before first unlock.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            // Save minimal marker in Device Protected Storage (available before first unlock)
            val dpContext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                context.createDeviceProtectedStorageContext()
            } else {
                context
            }
            dpContext.getSharedPreferences(PREFS_BOOT, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_LOCKED_BOOT, System.currentTimeMillis())
                .putBoolean(KEY_PENDING_BOOT_ALERT, true)
                .apply()
            return
        }

        if (action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON") {
            val um = context.getSystemService(UserManager::class.java)
            if (um != null && !um.isUserUnlocked) return

            val dpContext = context.createDeviceProtectedStorageContext()
            dpContext.getSharedPreferences(PREFS_BOOT, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_PENDING_BOOT_ALERT, false)
                .apply()

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val app = context.applicationContext as? SentinelleApp
                    val settings = app?.settingsRepository?.currentSettings()
                    if (settings?.protectionEnabled == true && settings.bootAlertEnabled) {
                        app.notificationHelper.showAlertNotification(
                            NotificationHelper.NOTIF_ID_BOOT,
                            context.getString(R.string.notif_boot_title),
                            context.getString(R.string.notif_boot_body)
                        )
                        AntiTheftForegroundService.startForEvent(context, AlertEventType.DEVICE_BOOT)
                        WorkScheduler.enqueuePendingEmailsSweep(context)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val PREFS_BOOT = "sentinelle_dp_boot"
        const val KEY_LAST_LOCKED_BOOT = "last_locked_boot"
        const val KEY_PENDING_BOOT_ALERT = "pending_boot_alert"
    }
}

/**
 * Monitors authorized SIM state changes and compares hashed SIM fingerprint
 * against the last known SIM saved by the owner.
 */
class SimStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != "android.intent.action.SIM_STATE_CHANGED") return
        val ss = intent.getStringExtra("ss") ?: return
        if (ss != "LOADED" && ss != "READY") return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? SentinelleApp ?: return@launch
                val settings = app.settingsRepository.currentSettings()
                if (!settings.protectionEnabled || !settings.simChangeAlertEnabled) return@launch

                val snapshot = SimInfoHelper.readSnapshot(context)
                val previousFp = settings.knownSimFingerprint
                if (previousFp.isBlank()) {
                    // First baseline registration — do not trigger a false alarm
                    app.settingsRepository.saveKnownSim(snapshot.fingerprint, snapshot.detailsText)
                } else if (previousFp != snapshot.fingerprint) {
                    app.settingsRepository.saveKnownSim(snapshot.fingerprint, snapshot.detailsText)
                    app.notificationHelper.showAlertNotification(
                        NotificationHelper.NOTIF_ID_SIM,
                        context.getString(R.string.notif_sim_title),
                        context.getString(R.string.notif_sim_body)
                    )
                    AntiTheftForegroundService.startForEvent(context, AlertEventType.SIM_CHANGED)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * Dynamically registered receiver for ACTION_USER_PRESENT so unlocking the phone
 * cleanly cancels any pending false-alert email within the grace delay.
 */
class UnlockStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_USER_PRESENT) {
            AntiTheftForegroundService.cancelPendingAlerts(context)
        }
    }
}
