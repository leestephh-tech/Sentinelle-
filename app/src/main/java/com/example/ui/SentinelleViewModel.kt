package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SentinelleApp
import com.example.data.db.AlertEntity
import com.example.data.model.AlertEventType
import com.example.data.model.AlertStatus
import com.example.data.model.AppSettings
import com.example.data.model.LocationSnapshot
import com.example.data.model.SimSnapshot
import com.example.data.model.SmtpPreset
import com.example.security.EmailSendResult
import com.example.security.LocationHelper
import com.example.security.PermissionHelper
import com.example.security.SecurityReadiness
import com.example.security.SimInfoHelper
import com.example.security.SmtpEmailSender
import com.example.security.WorkScheduler
import com.example.service.AntiTheftForegroundService
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SentinelleUiState(
    val settings: AppSettings = AppSettings(),
    val alerts: List<AlertEntity> = emptyList(),
    val readiness: SecurityReadiness = SecurityReadiness(
        cameraGranted = false,
        audioGranted = false,
        locationGranted = false,
        fineLocationGranted = false,
        phoneStateGranted = false,
        notificationsGranted = false,
        deviceAdminActive = false,
        batteryUnrestricted = false,
        networkAvailable = false
    ),
    val hasSavedSmtpPassword: Boolean = false,
    val simSnapshot: SimSnapshot? = null,
    val lastManualLocation: LocationSnapshot? = null,
    val isFetchingLocation: Boolean = false,
    val isTestingEmail: Boolean = false,
    val emailTestStatus: String? = null,
    val emailTestSuccess: Boolean? = null,
    val storageBytes: Long = 0L,
    val locationServicesEnabled: Boolean = false
) {
    val pendingAlertsCount: Int
        get() = alerts.count {
            it.parsedStatus == AlertStatus.PENDING_OFFLINE ||
                it.parsedStatus == AlertStatus.PENDING_DELAY ||
                it.parsedStatus == AlertStatus.FAILED_SEND
        }

    val isEmailReady: Boolean
        get() = settings.recipientEmail.isNotBlank() &&
            settings.smtpHost.isNotBlank() &&
            settings.smtpUsername.isNotBlank() &&
            hasSavedSmtpPassword
}

class SentinelleViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SentinelleApp
    private val settingsRepo = app.settingsRepository
    private val alertRepo = app.alertRepository
    private val credentialStore = app.credentialStore

    private val _readiness = MutableStateFlow(PermissionHelper.readiness(application))
    private val _hasPassword = MutableStateFlow(credentialStore.hasSmtpPassword())
    private val _simSnapshot = MutableStateFlow<SimSnapshot?>(null)
    private val _lastManualLocation = MutableStateFlow<LocationSnapshot?>(null)
    private val _isFetchingLocation = MutableStateFlow(false)
    private val _isTestingEmail = MutableStateFlow(false)
    private val _emailTestStatus = MutableStateFlow<String?>(null)
    private val _emailTestSuccess = MutableStateFlow<Boolean?>(null)
    private val _storageBytes = MutableStateFlow(0L)
    private val _locationEnabled = MutableStateFlow(LocationHelper.isLocationServiceEnabled(application))

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val uiState: StateFlow<SentinelleUiState> = combine(
        settingsRepo.settingsFlow,
        alertRepo.allAlerts,
        _readiness,
        _hasPassword,
        combine(
            _simSnapshot,
            _lastManualLocation,
            _isFetchingLocation,
            _isTestingEmail,
            _emailTestStatus,
            _emailTestSuccess,
            _storageBytes,
            _locationEnabled
        ) { arr ->
            ExtraUiBundle(
                sim = arr[0] as SimSnapshot?,
                loc = arr[1] as LocationSnapshot?,
                fetchingLoc = arr[2] as Boolean,
                testingEmail = arr[3] as Boolean,
                emailStatus = arr[4] as String?,
                emailSuccess = arr[5] as Boolean?,
                storageBytes = arr[6] as Long,
                locEnabled = arr[7] as Boolean
            )
        }
    ) { settings, alerts, readiness, hasPwd, extra ->
        SentinelleUiState(
            settings = settings,
            alerts = alerts,
            readiness = readiness,
            hasSavedSmtpPassword = hasPwd,
            simSnapshot = extra.sim,
            lastManualLocation = extra.loc,
            isFetchingLocation = extra.fetchingLoc,
            isTestingEmail = extra.testingEmail,
            emailTestStatus = extra.emailStatus,
            emailTestSuccess = extra.emailSuccess,
            storageBytes = extra.storageBytes,
            locationServicesEnabled = extra.locEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SentinelleUiState(readiness = PermissionHelper.readiness(application))
    )

    private data class ExtraUiBundle(
        val sim: SimSnapshot?,
        val loc: LocationSnapshot?,
        val fetchingLoc: Boolean,
        val testingEmail: Boolean,
        val emailStatus: String?,
        val emailSuccess: Boolean?,
        val storageBytes: Long,
        val locEnabled: Boolean
    )

    init {
        refreshSystemState()
    }

    fun refreshSystemState() {
        val ctx = getApplication<Application>()
        _readiness.value = PermissionHelper.readiness(ctx)
        _hasPassword.value = credentialStore.hasSmtpPassword()
        _locationEnabled.value = LocationHelper.isLocationServiceEnabled(ctx)
        viewModelScope.launch {
            _simSnapshot.value = withContext(Dispatchers.IO) { SimInfoHelper.readSnapshot(ctx) }
            _storageBytes.value = withContext(Dispatchers.IO) { alertRepo.evidenceStorageBytes() }
        }
    }

    fun observeAlert(alertId: Long) = alertRepo.observeById(alertId)

    fun triggerRealTestCapture() {
        val ctx = getApplication<Application>()
        val started = AntiTheftForegroundService.startForEvent(
            context = ctx,
            eventType = AlertEventType.MANUAL_TEST,
            fromForegroundUi = true
        )
        if (started) {
            emitMessage("Capture réelle lancée. Suivez la notification ou l'historique.")
        } else {
            emitMessage("Impossible de démarrer le service. Vérifiez les autorisations.")
        }
    }

    fun cancelPendingAlerts() {
        AntiTheftForegroundService.cancelPendingAlerts(getApplication())
        emitMessage("Annulation des alertes en délai demandée.")
    }

    fun fetchLiveLocation() {
        if (_isFetchingLocation.value) return
        _isFetchingLocation.value = true
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val loc = LocationHelper.fetchSingleLocation(ctx)
            _lastManualLocation.value = loc
            _isFetchingLocation.value = false
            _locationEnabled.value = LocationHelper.isLocationServiceEnabled(ctx)
            if (loc != null) {
                emitMessage("Position actualisée (±${loc.accuracyMeters.toInt()} m).")
            } else {
                emitMessage("Position indisponible : vérifiez l'autorisation GPS et le service de localisation.")
            }
        }
    }

    fun registerCurrentSimAsReference() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val snapshot = withContext(Dispatchers.IO) { SimInfoHelper.readSnapshot(ctx) }
            _simSnapshot.value = snapshot
            settingsRepo.saveKnownSim(snapshot.fingerprint, snapshot.detailsText)
            emitMessage("Empreinte SIM actuelle enregistrée comme référence.")
        }
    }

    fun saveEmailSettings(
        recipientEmail: String,
        preset: SmtpPreset,
        smtpHost: String,
        smtpPort: Int,
        smtpUsername: String,
        smtpUseSsl: Boolean,
        newPassword: String?
    ) {
        viewModelScope.launch {
            settingsRepo.saveEmailConfig(
                recipientEmail = recipientEmail,
                smtpPreset = preset,
                smtpHost = smtpHost,
                smtpPort = smtpPort,
                smtpUsername = smtpUsername,
                smtpUseSsl = smtpUseSsl
            )
            if (newPassword != null && newPassword.isNotBlank()) {
                credentialStore.saveSmtpPassword(newPassword.trim())
            }
            _hasPassword.value = credentialStore.hasSmtpPassword()
            _emailTestStatus.value = null
            _emailTestSuccess.value = null
            emitMessage("Configuration e-mail enregistrée de façon sécurisée.")
        }
    }

    fun clearSavedSmtpPassword() {
        credentialStore.clear()
        _hasPassword.value = false
        emitMessage("Mot de passe SMTP supprimé du coffre Android Keystore.")
    }

    fun sendTestEmail() {
        if (_isTestingEmail.value) return
        _isTestingEmail.value = true
        _emailTestStatus.value = "Connexion SMTP sécurisée en cours…"
        _emailTestSuccess.value = null
        viewModelScope.launch {
            val settings = settingsRepo.currentSettings()
            val pwd = credentialStore.getSmtpPassword()
            when (val res = SmtpEmailSender.sendTestEmail(settings, pwd)) {
                is EmailSendResult.Success -> {
                    _emailTestSuccess.value = true
                    _emailTestStatus.value = "E-mail de test envoyé avec succès à ${settings.recipientEmail}."
                }
                is EmailSendResult.Failure -> {
                    _emailTestSuccess.value = false
                    _emailTestStatus.value = "Échec : ${res.reason}"
                }
            }
            _isTestingEmail.value = false
        }
    }

    fun retryAllPendingEmails() {
        val ctx = getApplication<Application>()
        WorkScheduler.enqueuePendingEmailsSweep(ctx)
        emitMessage("Tentative de renvoi des alertes en attente programmée (WorkManager).")
    }

    fun retrySingleAlertEmail(alertId: Long) {
        viewModelScope.launch {
            val alert = alertRepo.getById(alertId) ?: return@launch
            if (alert.parsedStatus == AlertStatus.SENT) {
                emitMessage("Cette alerte a déjà été envoyée.")
                return@launch
            }
            alertRepo.update(alert.copy(status = AlertStatus.PENDING_OFFLINE.code, lastSendError = null))
            WorkScheduler.enqueueAlertEmail(getApplication(), alertId)
            emitMessage("Alerte replacée en file d'envoi.")
        }
    }

    fun deleteAlert(alert: AlertEntity) {
        viewModelScope.launch {
            alertRepo.deleteAlert(alert)
            _storageBytes.value = withContext(Dispatchers.IO) { alertRepo.evidenceStorageBytes() }
            emitMessage("Alerte et preuves locales supprimées.")
        }
    }

    fun deleteAllAlerts() {
        viewModelScope.launch {
            alertRepo.deleteAllAlertsAndFiles()
            _storageBytes.value = 0L
            emitMessage("Historique et fichiers de preuves intégralement effacés.")
        }
    }

    fun setProtectionEnabled(value: Boolean) = viewModelScope.launch {
        settingsRepo.setProtectionEnabled(value)
    }

    fun setFrontCameraEnabled(value: Boolean) = viewModelScope.launch {
        settingsRepo.setFrontCameraEnabled(value)
    }

    fun setFrontBurstCount(value: Int) = viewModelScope.launch {
        settingsRepo.setFrontBurstCount(value)
    }

    fun setRearCameraEnabled(value: Boolean) = viewModelScope.launch {
        settingsRepo.setRearCameraEnabled(value)
    }

    fun setVideoEnabled(value: Boolean) = viewModelScope.launch {
        settingsRepo.setVideoEnabled(value)
    }

    fun setVideoDurationSeconds(value: Int) = viewModelScope.launch {
        settingsRepo.setVideoDurationSeconds(value)
    }

    fun setAudioEnabled(value: Boolean) = viewModelScope.launch {
        settingsRepo.setAudioEnabled(value)
    }

    fun setLocationEnabled(value: Boolean) = viewModelScope.launch {
        settingsRepo.setLocationEnabled(value)
    }

    fun setEmailAlertsEnabled(value: Boolean) = viewModelScope.launch {
        settingsRepo.setEmailAlertsEnabled(value)
    }

    fun setSimChangeAlertEnabled(value: Boolean) = viewModelScope.launch {
        settingsRepo.setSimChangeAlertEnabled(value)
    }

    fun setBootAlertEnabled(value: Boolean) = viewModelScope.launch {
        settingsRepo.setBootAlertEnabled(value)
    }

    fun setFalseAlertDelaySeconds(value: Int) = viewModelScope.launch {
        settingsRepo.setFalseAlertDelaySeconds(value)
    }

    fun setKeepCancelledEvidence(value: Boolean) = viewModelScope.launch {
        settingsRepo.setKeepCancelledEvidence(value)
    }

    fun setMaxAlertsStored(value: Int) = viewModelScope.launch {
        settingsRepo.setMaxAlertsStored(value)
        alertRepo.pruneOldAlerts(value)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        settingsRepo.setThemeMode(mode)
    }

    private fun emitMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }
}
