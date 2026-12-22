package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CameraRear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCameraFront
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.SentinelleUiState
import com.example.ui.components.Formatters
import com.example.ui.components.InfoBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SentinelleTopBar
import com.example.ui.components.SettingSwitchRow
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.StatusArmed
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusWarning
import java.io.File
import kotlin.math.roundToInt

@Composable
fun CaptureScreen(
    uiState: SentinelleUiState,
    onBack: () -> Unit,
    onToggleFront: (Boolean) -> Unit,
    onSetBurstCount: (Int) -> Unit,
    onToggleRear: (Boolean) -> Unit,
    onToggleVideo: (Boolean) -> Unit,
    onSetVideoDuration: (Int) -> Unit,
    onToggleAudio: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onTestCapture: () -> Unit,
    onOpenAlertDetail: (Long) -> Unit
) {
    val s = uiState.settings
    val mediaAlerts = uiState.alerts.filter {
        !it.frontPhotoPath.isNullOrBlank() ||
            !it.rearPhotoPath.isNullOrBlank() ||
            !it.videoThumbnailPath.isNullOrBlank()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SentinelleTopBar(
            title = "Capture photo & vidéo",
            subtitle = "Toutes les options débloquées gratuitement",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!uiState.readiness.cameraGranted) {
                item {
                    InfoBannerCard(
                        icon = Icons.Filled.CameraAlt,
                        title = "Autorisation caméra manquante",
                        body = "Accordez l'accès à la caméra (et au microphone pour le son) afin de capturer des preuves réelles.",
                        accentColor = StatusWarning
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onRequestPermissions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("capture_request_permissions_button")
                    ) {
                        Text("Accorder les autorisations")
                    }
                }
            }

            item {
                SectionHeader(title = "Photographie automatique")
                TacticalCard {
                    Column {
                        SettingSwitchRow(
                            icon = Icons.Filled.PhotoCameraFront,
                            title = "Caméra avant (intrus)",
                            subtitle = "Capture la personne face à l'écran en qualité optimale.",
                            checked = s.frontCameraEnabled,
                            onCheckedChange = onToggleFront,
                            testTag = "capture_front_switch"
                        )
                        if (s.frontCameraEnabled) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Prises :",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilterChip(
                                    selected = s.frontBurstCount == 1,
                                    onClick = { onSetBurstCount(1) },
                                    label = { Text("1 photo") },
                                    modifier = Modifier.testTag("capture_burst_1")
                                )
                                FilterChip(
                                    selected = s.frontBurstCount >= 2,
                                    onClick = { onSetBurstCount(2) },
                                    label = { Text("2 photos") },
                                    modifier = Modifier.testTag("capture_burst_2")
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            icon = Icons.Filled.CameraRear,
                            title = "Caméra arrière (environnement)",
                            subtitle = "Prend une photo supplémentaire de l'endroit autour du téléphone.",
                            checked = s.rearCameraEnabled,
                            onCheckedChange = onToggleRear,
                            testTag = "capture_rear_switch"
                        )
                    }
                }
            }

            item {
                SectionHeader(title = "Vidéo & audio (débloqué)")
                TacticalCard {
                    Column {
                        SettingSwitchRow(
                            icon = Icons.Filled.Videocam,
                            title = "Vidéo frontale automatique",
                            subtitle = "Enregistrée en stockage privé avec génération de miniature.",
                            checked = s.videoEnabled,
                            onCheckedChange = onToggleVideo,
                            testTag = "capture_video_switch"
                        )
                        if (s.videoEnabled) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Durée d'enregistrement",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                StatusPill(
                                    text = "${s.videoDurationSeconds} s",
                                    color = StatusArmed
                                )
                            }
                            Slider(
                                value = s.videoDurationSeconds.toFloat(),
                                onValueChange = { onSetVideoDuration(it.roundToInt()) },
                                valueRange = 5f..30f,
                                steps = 4,
                                modifier = Modifier
                                    .padding(horizontal = 16.dp)
                                    .testTag("capture_video_duration_slider")
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingSwitchRow(
                            icon = Icons.Filled.Mic,
                            title = "Enregistrement audio",
                            subtitle = "Capture la voix et l'ambiance sonore avec la vidéo.",
                            checked = s.audioEnabled,
                            enabled = s.videoEnabled,
                            onCheckedChange = onToggleAudio,
                            testTag = "capture_audio_switch"
                        )
                    }
                }
            }

            item {
                TacticalCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SdStorage,
                            contentDescription = null,
                            tint = StatusInfo
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Stockage privé des preuves",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Isolé dans l'espace interne chiffré de l'application.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.storageSize(uiState.storageBytes),
                            style = MaterialTheme.typography.labelLarge,
                            color = StatusInfo
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = onTestCapture,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("capture_run_test_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Lancer une capture réelle de test")
                }
            }

            if (mediaAlerts.isNotEmpty()) {
                item {
                    SectionHeader(title = "Dernières captures locales")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(mediaAlerts.take(8), key = { it.id }) { alert ->
                            val thumbPath = alert.frontPhotoPath
                                ?: alert.videoThumbnailPath
                                ?: alert.rearPhotoPath
                            Box(
                                modifier = Modifier
                                    .size(110.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { onOpenAlertDetail(alert.id) }
                                    .testTag("capture_thumb_${alert.id}")
                            ) {
                                if (thumbPath != null && File(thumbPath).exists()) {
                                    AsyncImage(
                                        model = File(thumbPath),
                                        contentDescription = "Aperçu de preuve",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (!alert.videoPath.isNullOrBlank()) "Photo + Vidéo" else "Photo",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
