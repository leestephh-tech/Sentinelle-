package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.SmtpPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sentinelleDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sentinelle_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val PROTECTION_ENABLED = booleanPreferencesKey("protection_enabled")
        val FRONT_CAMERA_ENABLED = booleanPreferencesKey("front_camera_enabled")
        val FRONT_BURST_COUNT = intPreferencesKey("front_burst_count")
        val REAR_CAMERA_ENABLED = booleanPreferencesKey("rear_camera_enabled")
        val VIDEO_ENABLED = booleanPreferencesKey("video_enabled")
        val VIDEO_DURATION_SECONDS = intPreferencesKey("video_duration_seconds")
        val AUDIO_ENABLED = booleanPreferencesKey("audio_enabled")
        val LOCATION_ENABLED = booleanPreferencesKey("location_enabled")
        val EMAIL_ALERTS_ENABLED = booleanPreferencesKey("email_alerts_enabled")
        val SIM_CHANGE_ALERT_ENABLED = booleanPreferencesKey("sim_change_alert_enabled")
        val BOOT_ALERT_ENABLED = booleanPreferencesKey("boot_alert_enabled")
        val FALSE_ALERT_DELAY_SECONDS = intPreferencesKey("false_alert_delay_seconds")
        val KEEP_CANCELLED_EVIDENCE = booleanPreferencesKey("keep_cancelled_evidence")
        val MAX_ALERTS_STORED = intPreferencesKey("max_alerts_stored")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val RECIPIENT_EMAIL = stringPreferencesKey("recipient_email")
        val SMTP_HOST = stringPreferencesKey("smtp_host")
        val SMTP_PORT = intPreferencesKey("smtp_port")
        val SMTP_USERNAME = stringPreferencesKey("smtp_username")
        val SMTP_USE_SSL = booleanPreferencesKey("smtp_use_ssl")
        val SMTP_PRESET = stringPreferencesKey("smtp_preset")
        val KNOWN_SIM_FINGERPRINT = stringPreferencesKey("known_sim_fingerprint")
        val KNOWN_SIM_SUMMARY = stringPreferencesKey("known_sim_summary")
    }

    val settingsFlow: Flow<AppSettings> = context.sentinelleDataStore.data.map { prefs ->
        AppSettings(
            protectionEnabled = prefs[Keys.PROTECTION_ENABLED] ?: true,
            frontCameraEnabled = prefs[Keys.FRONT_CAMERA_ENABLED] ?: true,
            frontBurstCount = (prefs[Keys.FRONT_BURST_COUNT] ?: 2).coerceIn(1, 3),
            rearCameraEnabled = prefs[Keys.REAR_CAMERA_ENABLED] ?: true,
            videoEnabled = prefs[Keys.VIDEO_ENABLED] ?: true,
            videoDurationSeconds = (prefs[Keys.VIDEO_DURATION_SECONDS] ?: 20).coerceIn(5, 30),
            audioEnabled = prefs[Keys.AUDIO_ENABLED] ?: true,
            locationEnabled = prefs[Keys.LOCATION_ENABLED] ?: true,
            emailAlertsEnabled = prefs[Keys.EMAIL_ALERTS_ENABLED] ?: true,
            simChangeAlertEnabled = prefs[Keys.SIM_CHANGE_ALERT_ENABLED] ?: true,
            bootAlertEnabled = prefs[Keys.BOOT_ALERT_ENABLED] ?: true,
            falseAlertDelaySeconds = (prefs[Keys.FALSE_ALERT_DELAY_SECONDS] ?: 10).coerceIn(0, 30),
            keepCancelledEvidence = prefs[Keys.KEEP_CANCELLED_EVIDENCE] ?: false,
            maxAlertsStored = (prefs[Keys.MAX_ALERTS_STORED] ?: 50).coerceIn(10, 100),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            recipientEmail = prefs[Keys.RECIPIENT_EMAIL] ?: "",
            smtpHost = prefs[Keys.SMTP_HOST] ?: SmtpPreset.GMAIL.host,
            smtpPort = prefs[Keys.SMTP_PORT] ?: SmtpPreset.GMAIL.port,
            smtpUsername = prefs[Keys.SMTP_USERNAME] ?: "",
            smtpUseSsl = prefs[Keys.SMTP_USE_SSL] ?: true,
            smtpPreset = prefs[Keys.SMTP_PRESET] ?: SmtpPreset.GMAIL.name,
            knownSimFingerprint = prefs[Keys.KNOWN_SIM_FINGERPRINT] ?: "",
            knownSimSummary = prefs[Keys.KNOWN_SIM_SUMMARY] ?: ""
        )
    }

    suspend fun currentSettings(): AppSettings = settingsFlow.first()

    suspend fun setProtectionEnabled(value: Boolean) = update { it[Keys.PROTECTION_ENABLED] = value }
    suspend fun setFrontCameraEnabled(value: Boolean) = update { it[Keys.FRONT_CAMERA_ENABLED] = value }
    suspend fun setFrontBurstCount(value: Int) = update { it[Keys.FRONT_BURST_COUNT] = value.coerceIn(1, 3) }
    suspend fun setRearCameraEnabled(value: Boolean) = update { it[Keys.REAR_CAMERA_ENABLED] = value }
    suspend fun setVideoEnabled(value: Boolean) = update { it[Keys.VIDEO_ENABLED] = value }
    suspend fun setVideoDurationSeconds(value: Int) = update { it[Keys.VIDEO_DURATION_SECONDS] = value.coerceIn(5, 30) }
    suspend fun setAudioEnabled(value: Boolean) = update { it[Keys.AUDIO_ENABLED] = value }
    suspend fun setLocationEnabled(value: Boolean) = update { it[Keys.LOCATION_ENABLED] = value }
    suspend fun setEmailAlertsEnabled(value: Boolean) = update { it[Keys.EMAIL_ALERTS_ENABLED] = value }
    suspend fun setSimChangeAlertEnabled(value: Boolean) = update { it[Keys.SIM_CHANGE_ALERT_ENABLED] = value }
    suspend fun setBootAlertEnabled(value: Boolean) = update { it[Keys.BOOT_ALERT_ENABLED] = value }
    suspend fun setFalseAlertDelaySeconds(value: Int) = update { it[Keys.FALSE_ALERT_DELAY_SECONDS] = value.coerceIn(0, 30) }
    suspend fun setKeepCancelledEvidence(value: Boolean) = update { it[Keys.KEEP_CANCELLED_EVIDENCE] = value }
    suspend fun setMaxAlertsStored(value: Int) = update { it[Keys.MAX_ALERTS_STORED] = value.coerceIn(10, 100) }
    suspend fun setThemeMode(mode: ThemeMode) = update { it[Keys.THEME_MODE] = mode.name }

    suspend fun saveEmailConfig(
        recipientEmail: String,
        smtpPreset: SmtpPreset,
        smtpHost: String,
        smtpPort: Int,
        smtpUsername: String,
        smtpUseSsl: Boolean
    ) {
        update {
            it[Keys.RECIPIENT_EMAIL] = recipientEmail.trim()
            it[Keys.SMTP_PRESET] = smtpPreset.name
            it[Keys.SMTP_HOST] = smtpHost.trim()
            it[Keys.SMTP_PORT] = smtpPort.coerceIn(1, 65535)
            it[Keys.SMTP_USERNAME] = smtpUsername.trim()
            it[Keys.SMTP_USE_SSL] = smtpUseSsl
        }
    }

    suspend fun saveKnownSim(fingerprint: String, summary: String) {
        update {
            it[Keys.KNOWN_SIM_FINGERPRINT] = fingerprint
            it[Keys.KNOWN_SIM_SUMMARY] = summary
        }
    }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.sentinelleDataStore.edit(block)
    }
}
