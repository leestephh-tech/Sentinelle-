package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.SmtpPreset
import com.example.ui.SentinelleUiState
import com.example.ui.components.InfoBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SentinelleTopBar
import com.example.ui.components.SettingSwitchRow
import com.example.ui.components.TacticalCard
import com.example.ui.theme.StatusArmed
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusWarning

@Composable
fun AlertsScreen(
    uiState: SentinelleUiState,
    onBack: () -> Unit,
    onToggleEmailAlerts: (Boolean) -> Unit,
    onSaveConfig: (
        recipient: String,
        preset: SmtpPreset,
        host: String,
        port: Int,
        username: String,
        useSsl: Boolean,
        newPassword: String?
    ) -> Unit,
    onClearPassword: () -> Unit,
    onSendTestEmail: () -> Unit,
    onRetryPendingQueue: () -> Unit
) {
    val s = uiState.settings
    var recipient by remember { mutableStateOf(s.recipientEmail) }
    var preset by remember {
        mutableStateOf(
            runCatching { SmtpPreset.valueOf(s.smtpPreset) }.getOrDefault(SmtpPreset.GMAIL)
        )
    }
    var host by remember { mutableStateOf(s.smtpHost) }
    var portText by remember { mutableStateOf(s.smtpPort.toString()) }
    var username by remember { mutableStateOf(s.smtpUsername) }
    var useSsl by remember { mutableStateOf(s.smtpUseSsl) }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(s.recipientEmail, s.smtpHost, s.smtpPort, s.smtpUsername, s.smtpUseSsl, s.smtpPreset) {
        if (recipient.isEmpty() && s.recipientEmail.isNotEmpty()) recipient = s.recipientEmail
        if (username.isEmpty() && s.smtpUsername.isNotEmpty()) username = s.smtpUsername
        if (host.isEmpty() && s.smtpHost.isNotEmpty()) host = s.smtpHost
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SentinelleTopBar(
            title = "Alertes e-mail",
            subtitle = "SMTP sécurisé & chiffrement Android Keystore",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TacticalCard {
                    SettingSwitchRow(
                        icon = Icons.Filled.Email,
                        title = "Envoyer les alertes par e-mail",
                        subtitle = "Joint photos avant/arrière, vidéo 20s, GPS, Google Maps et infos SIM.",
                        checked = s.emailAlertsEnabled,
                        onCheckedChange = onToggleEmailAlerts,
                        testTag = "alerts_email_enabled_switch"
                    )
                }
            }

            item {
                SectionHeader(title = "Destinataire")
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        OutlinedTextField(
                            value = recipient,
                            onValueChange = { recipient = it },
                            label = { Text("Adresse e-mail qui reçoit les alertes") },
                            placeholder = { Text("votre.nom@exemple.com") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("alerts_recipient_input")
                        )
                    }
                }
            }

            item {
                SectionHeader(title = "Fournisseur SMTP")
                TacticalCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SmtpPreset.entries.forEach { p ->
                                FilterChip(
                                    selected = preset == p,
                                    onClick = {
                                        preset = p
                                        if (p != SmtpPreset.CUSTOM) {
                                            host = p.host
                                            portText = p.port.toString()
                                            useSsl = p.useSsl
                                        }
                                    },
                                    label = { Text(p.label) },
                                    modifier = Modifier.testTag("alerts_preset_${p.name}")
                                )
                            }
                        }

                        Text(
                            text = preset.helpNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = host,
                                onValueChange = { host = it },
                                label = { Text("Serveur SMTP") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(2f)
                                    .testTag("alerts_host_input")
                            )
                            OutlinedTextField(
                                value = portText,
                                onValueChange = { portText = it.filter(Char::isDigit) },
                                label = { Text("Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alerts_port_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (useSsl) "SSL/TLS direct (port 465)" else "STARTTLS (port 587)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Connexion chiffrée obligatoire.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = useSsl,
                                onCheckedChange = { useSsl = it },
                                modifier = Modifier.testTag("alerts_ssl_switch")
                            )
                        }

                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("E-mail expéditeur (compte SMTP)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("alerts_username_input")
                        )

                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = {
                                Text(
                                    if (uiState.hasSavedSmtpPassword) "Nouveau mot de passe (laisser vide pour conserver)"
                                    else "Mot de passe d'application SMTP"
                                )
                            },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showPassword = !showPassword },
                                    modifier = Modifier.testTag("alerts_toggle_password_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Afficher/Masquer"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("alerts_password_input")
                        )

                        if (uiState.hasSavedSmtpPassword) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Mot de passe chiffré via Android Keystore",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusArmed
                                )
                                IconButton(
                                    onClick = onClearPassword,
                                    modifier = Modifier.testTag("alerts_clear_password_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Effacer le mot de passe",
                                        tint = StatusDanger
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    onSaveConfig(
                                        recipient,
                                        preset,
                                        host,
                                        portText.toIntOrNull() ?: 465,
                                        username,
                                        useSsl,
                                        passwordInput.takeIf { it.isNotBlank() }
                                    )
                                    passwordInput = ""
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alerts_save_button")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Enregistrer")
                            }
                            OutlinedButton(
                                onClick = onSendTestEmail,
                                enabled = !uiState.isTestingEmail,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alerts_test_email_button")
                            ) {
                                if (uiState.isTestingEmail) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Tester")
                            }
                        }
                    }
                }
            }

            if (!uiState.emailTestStatus.isNullOrBlank()) {
                item {
                    InfoBannerCard(
                        icon = Icons.Filled.Email,
                        title = when (uiState.emailTestSuccess) {
                            true -> "Test réussi"
                            false -> "Échec du test"
                            null -> "Test en cours"
                        },
                        body = uiState.emailTestStatus,
                        accentColor = when (uiState.emailTestSuccess) {
                            true -> StatusArmed
                            false -> StatusDanger
                            null -> StatusInfo
                        }
                    )
                }
            }

            item {
                SectionHeader(title = "File hors connexion (WorkManager)")
                TacticalCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = null,
                            tint = if (uiState.pendingAlertsCount > 0) StatusWarning else StatusArmed
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.pendingAlertsCount > 0) {
                                    "${uiState.pendingAlertsCount} alerte(s) en attente"
                                } else {
                                    "Aucune alerte en attente"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Réessaie automatiquement dès le retour d'Internet, sans doublon.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onRetryPendingQueue,
                            modifier = Modifier.testTag("alerts_retry_queue_button")
                        ) {
                            Text("Forcer")
                        }
                    }
                }
            }

            item {
                InfoBannerCard(
                    icon = Icons.Filled.Lock,
                    title = "Aucun identifiant intégré au code source",
                    body = "Vos identifiants SMTP restent chiffrés localement sur cet appareil (AES-256-GCM dans Android Keystore) et ne transitent par aucun serveur tiers.",
                    accentColor = StatusInfo
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
