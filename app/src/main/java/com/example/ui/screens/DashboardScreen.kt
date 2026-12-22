package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCameraFront
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.AlertEntity
import com.example.ui.SentinelleUiState
import com.example.ui.components.AlertStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.Formatters
import com.example.ui.components.InfoBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.components.eventColor
import com.example.ui.components.eventIcon
import com.example.ui.theme.StatusArmed
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusWarning

@Composable
fun DashboardScreen(
    uiState: SentinelleUiState,
    onToggleProtection: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onTestCapture: () -> Unit,
    onRetryPending: () -> Unit,
    onCancelPendingDelay: () -> Unit,
    onNavigateToProtection: () -> Unit,
    onNavigateToCapture: () -> Unit,
    onNavigateToLocation: () -> Unit,
    onNavigateToAlerts: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onOpenAlertDetail: (Long) -> Unit
) {
    val isArmed = uiState.settings.protectionEnabled && uiState.readiness.deviceAdminActive
    val statusColor = when {
        !uiState.settings.protectionEnabled -> StatusDanger
        uiState.readiness.deviceAdminActive && uiState.readiness.scorePercent >= 70 -> StatusArmed
        else -> StatusWarning
    }

    val pendingDelay = uiState.alerts.any { it.status == "PENDING_DELAY" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "SENTINELLE",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Protection antivol locale · 100 % débloquée",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = if (isArmed) "ARMÉ" else if (uiState.settings.protectionEnabled) "PARTIEL" else "ARRÊTÉ",
                    color = statusColor
                )
            }
        }

        // Hero Radar Shield Banner
        item {
            HeroShieldCard(
                isArmed = isArmed,
                protectionEnabled = uiState.settings.protectionEnabled,
                readinessPercent = uiState.readiness.scorePercent,
                missingCount = uiState.readiness.missingCount,
                statusColor = statusColor,
                deviceAdminActive = uiState.readiness.deviceAdminActive,
                onToggleProtection = onToggleProtection,
                onFixSetup = {
                    if (uiState.readiness.missingCount > 0) onRequestPermissions()
                    else onNavigateToProtection()
                }
            )
        }

        // Urgent False-Alert Cancellation Banner
        item {
            AnimatedVisibility(visible = pendingDelay) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = StatusWarning.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = StatusWarning
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alerte en délai de grâce",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusWarning
                            )
                            Text(
                                text = "Vous pouvez annuler l'envoi maintenant.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        FilledTonalButton(
                            onClick = onCancelPendingDelay,
                            modifier = Modifier.testTag("dashboard_cancel_delay_button")
                        ) {
                            Text("Annuler")
                        }
                    }
                }
            }
        }

        // Offline Queue Banner
        item {
            AnimatedVisibility(visible = uiState.pendingAlertsCount > 0 && !pendingDelay) {
                TacticalCard(borderColor = StatusWarning.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = null,
                            tint = StatusWarning
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${uiState.pendingAlertsCount} alerte(s) en attente d'envoi",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (uiState.readiness.networkAvailable) "Connexion détectée. Renvoi possible." else "Sauvegardées hors connexion.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onRetryPending,
                            modifier = Modifier.testTag("dashboard_retry_pending_button")
                        ) {
                            Text("Renvoyer")
                        }
                    }
                }
            }
        }

        // Primary Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onTestCapture,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("dashboard_test_capture_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Tester capture")
                }
                OutlinedButton(
                    onClick = onNavigateToAlerts,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("dashboard_config_email_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.MarkEmailRead,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (uiState.isEmailReady) "E-mail prêt" else "Configurer e-mail")
                }
            }
        }

        // Quick Module Tiles (all 9 screens easily reachable!)
        item {
            SectionHeader(title = "Modules de sécurité")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModuleQuickTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.CameraAlt,
                        title = "Capture",
                        value = buildString {
                            append(if (uiState.settings.frontCameraEnabled) "AV" else "—")
                            append(" / ")
                            append(if (uiState.settings.rearCameraEnabled) "AR" else "—")
                            if (uiState.settings.videoEnabled) append(" · ${uiState.settings.videoDurationSeconds}s")
                        },
                        color = StatusArmed,
                        testTag = "tile_capture",
                        onClick = onNavigateToCapture
                    )
                    ModuleQuickTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.LocationOn,
                        title = "Localisation",
                        value = when {
                            !uiState.settings.locationEnabled -> "Désactivée"
                            uiState.readiness.locationGranted -> "GPS prêt"
                            else -> "Permission"
                        },
                        color = StatusInfo,
                        testTag = "tile_location",
                        onClick = onNavigateToLocation
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModuleQuickTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.MarkEmailRead,
                        title = "Alertes e-mail",
                        value = if (uiState.isEmailReady) "SMTP actif" else "À configurer",
                        color = if (uiState.isEmailReady) StatusArmed else StatusWarning,
                        testTag = "tile_alerts",
                        onClick = onNavigateToAlerts
                    )
                    ModuleQuickTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Info,
                        title = "À propos",
                        value = "Android 15 · Gratuit",
                        color = MaterialTheme.colorScheme.secondary,
                        testTag = "tile_about",
                        onClick = onNavigateToAbout
                    )
                }
            }
        }

        // Honest Reminder if Device Admin Missing
        if (!uiState.readiness.deviceAdminActive) {
            item {
                InfoBannerCard(
                    icon = Icons.Filled.Warning,
                    title = "Administrateur d'appareil requis",
                    body = "Pour détecter les codes PIN, mots de passe ou schémas incorrects sur l'écran de verrouillage Android 15, activez Sentinelle dans l'onglet Protection.",
                    accentColor = StatusWarning
                )
            }
        }

        // Recent Alerts Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Dernières alertes",
                    modifier = Modifier.weight(1f)
                )
                if (uiState.alerts.isNotEmpty()) {
                    Text(
                        text = "Tout voir (${uiState.alerts.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onNavigateToHistory)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("dashboard_view_all_alerts")
                    )
                }
            }
        }

        if (uiState.alerts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Shield,
                    title = "Aucune alerte enregistrée",
                    description = "Les captures d'échec de déverrouillage, changements de SIM et redémarrages apparaîtront ici. Utilisez « Tester capture » pour vérifier vos caméras et votre GPS."
                )
            }
        } else {
            items(uiState.alerts.take(3), key = { it.id }) { alert ->
                RecentAlertRow(
                    alert = alert,
                    onClick = { onOpenAlertDetail(alert.id) }
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun HeroShieldCard(
    isArmed: Boolean,
    protectionEnabled: Boolean,
    readinessPercent: Int,
    missingCount: Int,
    statusColor: Color,
    deviceAdminActive: Boolean,
    onToggleProtection: (Boolean) -> Unit,
    onFixSetup: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "radar")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    val bgBrush = Brush.linearGradient(
        colors = listOf(
            statusColor.copy(alpha = 0.22f),
            MaterialTheme.colorScheme.surfaceContainerLow,
            MaterialTheme.colorScheme.surfaceContainer
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(bgBrush)
    ) {
        // Subtle animated radar rings
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            val center = Offset(size.width * 0.85f, size.height * 0.35f)
            val maxR = size.height * 0.8f
            for (i in 0..2) {
                val progress = (pulse + i / 3f) % 1f
                drawCircle(
                    color = statusColor.copy(alpha = (1f - progress) * 0.18f),
                    radius = maxR * progress,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isArmed) Icons.Filled.GppGood else Icons.Filled.GppMaybe,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                isArmed -> "Protection active"
                                protectionEnabled -> "Configuration incomplète"
                                else -> "Protection en pause"
                            },
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            isArmed -> "Détection native prête sur votre écran de verrouillage."
                            !deviceAdminActive -> "Activez l'administrateur d'appareil pour surveiller les échecs PIN."
                            !protectionEnabled -> "Réactivez la protection pour reprendre la surveillance."
                            else -> "$missingCount réglage(s) système recommandé(s) pour une fiabilité optimale."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                ReadinessRing(percent = readinessPercent, color = statusColor)
            }

            Spacer(Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onToggleProtection(!protectionEnabled) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (protectionEnabled) MaterialTheme.colorScheme.surfaceContainerHighest else StatusArmed,
                        contentColor = if (protectionEnabled) MaterialTheme.colorScheme.onSurface else Color(0xFF042218)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_toggle_protection_button"),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(if (protectionEnabled) "Mettre en pause" else "Activer")
                }
                if (missingCount > 0) {
                    FilledTonalButton(
                        onClick = onFixSetup,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_fix_permissions_button"),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text("Vérifier ($missingCount)")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessRing(percent: Int, color: Color) {
    Box(
        modifier = Modifier.size(68.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = color.copy(alpha = 0.2f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * (percent.coerceIn(0, 100) / 100f),
                useCenter = false,
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun ModuleQuickTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    value: String,
    color: Color,
    testTag: String,
    onClick: () -> Unit
) {
    TacticalCard(
        modifier = modifier.testTag(testTag),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RecentAlertRow(
    alert: AlertEntity,
    onClick: () -> Unit
) {
    val type = alert.parsedEventType
    val color = eventColor(type)
    TacticalCard(
        onClick = onClick,
        modifier = Modifier.testTag("recent_alert_${alert.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = eventIcon(type),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = type.shortLabel,
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = Formatters.shortDate(alert.timestampMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (alert.hasAnyMedia) {
                Icon(
                    imageVector = Icons.Filled.PhotoCameraFront,
                    contentDescription = "Preuves média",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            AlertStatusBadge(status = alert.parsedStatus)
        }
    }
}
