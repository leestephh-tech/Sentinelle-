package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.SentinelleUiState
import com.example.ui.components.Formatters
import com.example.ui.components.NavigationLinkRow
import com.example.ui.components.PermissionStatusRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SentinelleTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.StatusArmed
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.ThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: SentinelleUiState,
    onRequestPermissions: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetMaxAlerts: (Int) -> Unit,
    onDeleteAllData: () -> Unit,
    onNavigateToAlerts: () -> Unit,
    onNavigateToCapture: () -> Unit,
    onNavigateToLocation: () -> Unit,
    onNavigateToAbout: () -> Unit
) {
    var showWipeConfirm by remember { mutableStateOf(false) }
    val r = uiState.readiness

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SentinelleTopBar(
            title = "Paramètres",
            subtitle = "Autorisations, batterie, thème & confidentialité"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Navigation hub to secondary screens
            item {
                SectionHeader(title = "Configuration détaillée")
                TacticalCard {
                    Column {
                        NavigationLinkRow(
                            icon = Icons.Filled.Email,
                            title = "Alertes par e-mail (SMTP)",
                            subtitle = if (uiState.isEmailReady) uiState.settings.recipientEmail else "À configurer",
                            onClick = onNavigateToAlerts,
                            testTag = "settings_nav_alerts",
                            badgeText = if (uiState.isEmailReady) "Prêt" else "Requis",
                            accentColor = if (uiState.isEmailReady) StatusArmed else StatusWarning
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationLinkRow(
                            icon = Icons.Filled.CameraAlt,
                            title = "Capture photo & vidéo",
                            subtitle = "Avant, arrière, vidéo ${uiState.settings.videoDurationSeconds}s, micro.",
                            onClick = onNavigateToCapture,
                            testTag = "settings_nav_capture",
                            accentColor = StatusArmed
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationLinkRow(
                            icon = Icons.Filled.LocationOn,
                            title = "Localisation GPS",
                            subtitle = "Précision et test en direct.",
                            onClick = onNavigateToLocation,
                            testTag = "settings_nav_location",
                            accentColor = StatusInfo
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationLinkRow(
                            icon = Icons.Filled.Info,
                            title = "À propos & limites Android 15",
                            subtitle = "100 % gratuit, sans pub, compatibilité Motorola Edge 2022.",
                            onClick = onNavigateToAbout,
                            testTag = "settings_nav_about",
                            accentColor = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Permissions checklist
            item {
                SectionHeader(title = "Autorisations système (${r.scorePercent}%)")
                TacticalCard {
                    Column {
                        PermissionStatusRow(
                            title = "Administrateur d'appareil",
                            subtitle = "Détection des échecs PIN/mot de passe/schéma",
                            granted = r.deviceAdminActive,
                            actionLabel = "Activer",
                            onAction = onRequestDeviceAdmin,
                            testTag = "perm_device_admin"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PermissionStatusRow(
                            title = "Caméra",
                            subtitle = "Photos avant/arrière et vidéo 20s",
                            granted = r.cameraGranted,
                            actionLabel = "Autoriser",
                            onAction = onRequestPermissions,
                            testTag = "perm_camera"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PermissionStatusRow(
                            title = "Microphone",
                            subtitle = "Audio optionnel de la vidéo de sécurité",
                            granted = r.audioGranted,
                            actionLabel = "Autoriser",
                            onAction = onRequestPermissions,
                            testTag = "perm_audio"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PermissionStatusRow(
                            title = "Localisation GPS",
                            subtitle = "Position exacte au moment d'une alerte",
                            granted = r.locationGranted,
                            actionLabel = "Autoriser",
                            onAction = onRequestPermissions,
                            testTag = "perm_location"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PermissionStatusRow(
                            title = "Téléphone (SIM)",
                            subtitle = "Opérateur et détection de changement de SIM",
                            granted = r.phoneStateGranted,
                            actionLabel = "Autoriser",
                            onAction = onRequestPermissions,
                            testTag = "perm_phone"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PermissionStatusRow(
                            title = "Notifications",
                            subtitle = "Service en arrière-plan & annulation de fausse alerte",
                            granted = r.notificationsGranted,
                            actionLabel = "Autoriser",
                            onAction = onRequestPermissions,
                            testTag = "perm_notifications"
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_android_details")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Ouvrir les paramètres Android de Sentinelle")
                }
            }

            // Battery optimization
            item {
                SectionHeader(title = "Batterie & arrière-plan")
                TacticalCard {
                    PermissionStatusRow(
                        title = "Exemption optimisation batterie",
                        subtitle = "Recommandée sur Motorola Edge 2022 (Android 15) pour fiabiliser les alertes différées.",
                        granted = r.batteryUnrestricted,
                        actionLabel = "Optimiser",
                        onAction = onRequestBatteryExemption,
                        testTag = "settings_battery_exemption"
                    )
                }
            }

            // Appearance Theme
            item {
                SectionHeader(title = "Apparence")
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text("Thème de l'interface", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiState.settings.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("settings_theme_${mode.name}")
                                )
                            }
                        }
                    }
                }
            }

            // History limit & Privacy wipe
            item {
                SectionHeader(title = "Stockage & confidentialité")
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Text("Alertes conservées", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(
                                text = "Max ${uiState.settings.maxAlertsStored}",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = uiState.settings.maxAlertsStored.toFloat(),
                            onValueChange = { onSetMaxAlerts((it / 5f).roundToInt() * 5) },
                            valueRange = 10f..100f,
                            steps = 17,
                            modifier = Modifier.testTag("settings_max_alerts_slider")
                        )
                        Text(
                            text = "Espace actuellement utilisé : ${Formatters.storageSize(uiState.storageBytes)} (stockage privé interne).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showWipeConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_wipe_all_button")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Effacer tout l'historique et les preuves")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text("Tout supprimer définitivement ?") },
            text = { Text("Toutes les alertes Room, photos, vidéos et miniatures privées seront effacées de votre appareil.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWipeConfirm = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusDanger),
                    modifier = Modifier.testTag("settings_confirm_wipe_button")
                ) {
                    Text("Tout effacer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) {
                    Text("Annuler")
                }
            }
        )
    }
}
