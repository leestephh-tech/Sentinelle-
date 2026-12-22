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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.SentinelleUiState
import com.example.ui.components.InfoBannerCard
import com.example.ui.components.NavigationLinkRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SentinelleTopBar
import com.example.ui.components.SettingSwitchRow
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.StatusArmed
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusWarning
import kotlin.math.roundToInt

@Composable
fun ProtectionScreen(
    uiState: SentinelleUiState,
    onToggleProtection: (Boolean) -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onDisableDeviceAdmin: () -> Unit,
    onSetDelaySeconds: (Int) -> Unit,
    onSetKeepCancelled: (Boolean) -> Unit,
    onToggleSimAlert: (Boolean) -> Unit,
    onRegisterSimBaseline: () -> Unit,
    onToggleBootAlert: (Boolean) -> Unit,
    onNavigateToCapture: () -> Unit,
    onNavigateToLocation: () -> Unit
) {
    val settings = uiState.settings
    val adminActive = uiState.readiness.deviceAdminActive

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SentinelleTopBar(
            title = "Protection",
            subtitle = "Détection native, délai anti-fausse alerte, SIM & démarrage"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TacticalCard {
                    SettingSwitchRow(
                        icon = Icons.Filled.Shield,
                        title = "Protection antivol globale",
                        subtitle = "Active la surveillance officielle sur l'appareil.",
                        checked = settings.protectionEnabled,
                        onCheckedChange = onToggleProtection,
                        testTag = "protection_master_switch"
                    )
                }
            }

            // Device Admin Card
            item {
                SectionHeader(title = "Détection d'échec de déverrouillage")
                TacticalCard(
                    borderColor = if (adminActive) StatusArmed.copy(alpha = 0.45f) else StatusWarning.copy(alpha = 0.55f)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = if (adminActive) StatusArmed else StatusWarning,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Administrateur d'appareil Android",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Détecte PIN, mot de passe et schéma erronés sans remplacer le verrouillage natif.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = if (adminActive) "Actif" else "Requis",
                                color = if (adminActive) StatusArmed else StatusWarning
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        if (adminActive) {
                            OutlinedButton(
                                onClick = onDisableDeviceAdmin,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("protection_disable_admin_button")
                            ) {
                                Text("Désactiver l'administrateur d'appareil")
                            }
                        } else {
                            Button(
                                onClick = onRequestDeviceAdmin,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("protection_enable_admin_button")
                            ) {
                                Text("Activer l'administrateur d'appareil")
                            }
                        }
                    }
                }
            }

            // False Alert Grace Delay
            item {
                SectionHeader(title = "Protection contre les fausses alertes")
                TacticalCard {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Délai avant envoi de l'alerte",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (settings.falseAlertDelaySeconds == 0) {
                                        "Envoi immédiat (aucun délai d'annulation)."
                                    } else {
                                        "Si vous déverrouillez dans les ${settings.falseAlertDelaySeconds}s, l'alerte est annulée."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = "${settings.falseAlertDelaySeconds} s",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.falseAlertDelaySeconds.toFloat(),
                            onValueChange = { onSetDelaySeconds(it.roundToInt()) },
                            valueRange = 0f..30f,
                            steps = 5,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .testTag("protection_delay_slider")
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            icon = Icons.Filled.RestoreFromTrash,
                            title = "Conserver les captures annulées",
                            subtitle = "Désactivé : supprime immédiatement les fichiers si c'était vous.",
                            checked = settings.keepCancelledEvidence,
                            onCheckedChange = onSetKeepCancelled,
                            testTag = "protection_keep_cancelled_switch"
                        )
                    }
                }
            }

            // SIM & Boot Triggers
            item {
                SectionHeader(title = "Événements système")
                TacticalCard {
                    Column {
                        SettingSwitchRow(
                            icon = Icons.Filled.SimCard,
                            title = "Alerte de changement de SIM",
                            subtitle = "Surveille les changements d'opérateur/abonnement autorisés.",
                            checked = settings.simChangeAlertEnabled,
                            onCheckedChange = onToggleSimAlert,
                            testTag = "protection_sim_alert_switch"
                        )
                        uiState.simSnapshot?.let { sim ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(bottom = 12.dp)
                            ) {
                                Text(
                                    text = sim.detailsText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onRegisterSimBaseline,
                                    modifier = Modifier.testTag("protection_register_sim_button")
                                ) {
                                    Text(
                                        if (settings.knownSimFingerprint.isBlank()) "Enregistrer cette SIM"
                                        else "Mettre à jour la SIM de référence"
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            icon = Icons.Filled.PowerSettingsNew,
                            title = "Alerte au redémarrage",
                            subtitle = "Détecte BOOT_COMPLETED et Direct Boot (verrouillé).",
                            checked = settings.bootAlertEnabled,
                            onCheckedChange = onToggleBootAlert,
                            testTag = "protection_boot_alert_switch"
                        )
                    }
                }
            }

            // Direct shortcuts to Capture & Location
            item {
                SectionHeader(title = "Réglages de collecte")
                TacticalCard {
                    Column {
                        NavigationLinkRow(
                            icon = Icons.Filled.CameraAlt,
                            title = "Paramètres de capture",
                            subtitle = "Caméra avant, arrière, vidéo ${settings.videoDurationSeconds}s et audio.",
                            onClick = onNavigateToCapture,
                            testTag = "protection_nav_capture",
                            accentColor = StatusArmed
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationLinkRow(
                            icon = Icons.Filled.LocationOn,
                            title = "Paramètres de localisation",
                            subtitle = "GPS haute précision, test en direct et lien Google Maps.",
                            onClick = onNavigateToLocation,
                            testTag = "protection_nav_location",
                            accentColor = StatusInfo
                        )
                    }
                }
            }

            item {
                InfoBannerCard(
                    icon = Icons.Filled.VerifiedUser,
                    title = "Transparence Android 15 (Motorola Edge 2022)",
                    body = "La biométrie échouée (empreinte/visage) ne déclenche pas onPasswordFailed sur Android. De plus, l'indicateur vert caméra/micro s'affiche toujours : aucune app légitime sans root ne peut le masquer.",
                    accentColor = StatusInfo
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
