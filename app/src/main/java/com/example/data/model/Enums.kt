package com.example.data.model

import com.example.ui.theme.ThemeMode

enum class AlertEventType(val code: String, val label: String, val shortLabel: String) {
    FAILED_UNLOCK("FAILED_UNLOCK", "Tentative de déverrouillage échouée", "Échec PIN/Mot de passe"),
    SIM_CHANGED("SIM_CHANGED", "Changement de carte SIM", "SIM modifiée"),
    DEVICE_BOOT("DEVICE_BOOT", "Redémarrage de l'appareil", "Démarrage"),
    MANUAL_TEST("MANUAL_TEST", "Test manuel de capture", "Test réel");

    companion object {
        fun fromCode(code: String): AlertEventType =
            entries.firstOrNull { it.code == code } ?: FAILED_UNLOCK
    }
}

enum class AlertStatus(val code: String, val label: String) {
    CAPTURING("CAPTURING", "Capture en cours"),
    PENDING_DELAY("PENDING_DELAY", "Délai d'annulation"),
    CANCELLED_OWNER("CANCELLED_OWNER", "Annulée (propriétaire)"),
    PENDING_OFFLINE("PENDING_OFFLINE", "En attente réseau"),
    SENDING("SENDING", "Envoi en cours"),
    SENT("SENT", "E-mail envoyé"),
    FAILED_SEND("FAILED_SEND", "Échec d'envoi"),
    LOCAL_ONLY("LOCAL_ONLY", "Locale uniquement");

    companion object {
        fun fromCode(code: String): AlertStatus =
            entries.firstOrNull { it.code == code } ?: LOCAL_ONLY
    }
}

enum class SmtpPreset(
    val label: String,
    val host: String,
    val port: Int,
    val useSsl: Boolean,
    val helpNote: String
) {
    GMAIL(
        label = "Gmail",
        host = "smtp.gmail.com",
        port = 465,
        useSsl = true,
        helpNote = "Utilisez un mot de passe d'application Google (validation en 2 étapes requise)."
    ),
    OUTLOOK(
        label = "Outlook / Hotmail",
        host = "smtp-mail.outlook.com",
        port = 587,
        useSsl = false,
        helpNote = "STARTTLS sur le port 587. Un mot de passe d'application peut être requis."
    ),
    YAHOO(
        label = "Yahoo Mail",
        host = "smtp.mail.yahoo.com",
        port = 465,
        useSsl = true,
        helpNote = "Générez un mot de passe d'application depuis la sécurité du compte Yahoo."
    ),
    PROTON(
        label = "Proton (Bridge/SMTP)",
        host = "smtp.protonmail.ch",
        port = 587,
        useSsl = false,
        helpNote = "Pour comptes professionnels SMTP compatibles Proton Mail."
    ),
    CUSTOM(
        label = "Personnalisé",
        host = "",
        port = 465,
        useSsl = true,
        helpNote = "Renseignez les paramètres SMTP SSL/TLS ou STARTTLS de votre fournisseur."
    )
}

data class AppSettings(
    val protectionEnabled: Boolean = true,
    val frontCameraEnabled: Boolean = true,
    val frontBurstCount: Int = 2,
    val rearCameraEnabled: Boolean = true,
    val videoEnabled: Boolean = true,
    val videoDurationSeconds: Int = 20,
    val audioEnabled: Boolean = true,
    val locationEnabled: Boolean = true,
    val emailAlertsEnabled: Boolean = true,
    val simChangeAlertEnabled: Boolean = true,
    val bootAlertEnabled: Boolean = true,
    val falseAlertDelaySeconds: Int = 10,
    val keepCancelledEvidence: Boolean = false,
    val maxAlertsStored: Int = 50,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val recipientEmail: String = "",
    val smtpHost: String = "smtp.gmail.com",
    val smtpPort: Int = 465,
    val smtpUsername: String = "",
    val smtpUseSsl: Boolean = true,
    val smtpPreset: String = SmtpPreset.GMAIL.name,
    val knownSimFingerprint: String = "",
    val knownSimSummary: String = ""
)

data class SimSnapshot(
    val stateLabel: String,
    val carrierName: String?,
    val displayName: String?,
    val countryIso: String?,
    val mccMnc: String?,
    val slotCount: Int,
    val fingerprint: String,
    val detailsText: String,
    val permissionGranted: Boolean
)

data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val source: String
) {
    val mapsUrl: String
        get() = "https://maps.google.com/?q=$latitude,$longitude"
}
