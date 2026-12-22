package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.AlertEntity
import com.example.data.model.AlertStatus
import com.example.security.EvidenceShareHelper
import com.example.ui.components.AlertStatusBadge
import com.example.ui.components.Formatters
import com.example.ui.components.InfoBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SentinelleTopBar
import com.example.ui.components.TacticalCard
import com.example.ui.theme.StatusArmed
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusWarning
import java.io.File

@Composable
fun AlertDetailScreen(
    alert: AlertEntity?,
    onBack: () -> Unit,
    onRetrySend: (Long) -> Unit,
    onDelete: (AlertEntity) -> Unit
) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SentinelleTopBar(
            title = alert?.parsedEventType?.shortLabel ?: "Détail d'alerte",
            subtitle = alert?.let { Formatters.dateTime(it.timestampMillis) },
            onBack = onBack,
            actions = {
                if (alert != null) {
                    IconButton(
                        onClick = { EvidenceShareHelper.shareAlert(context, alert) },
                        modifier = Modifier.testTag("detail_share_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Partager")
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("detail_delete_button")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Supprimer", tint = StatusDanger)
                    }
                }
            }
        )

        if (alert == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Alerte introuvable ou supprimée.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TacticalCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = alert.parsedEventType.label,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            AlertStatusBadge(status = alert.parsedStatus)
                        }
                        Text(
                            text = "Date : ${Formatters.dateTime(alert.timestampMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (alert.sendAttempts > 0) {
                            Text(
                                text = "Tentatives d'envoi e-mail : ${alert.sendAttempts}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!alert.lastSendError.isNullOrBlank()) {
                            Text(
                                text = "Dernière erreur : ${alert.lastSendError}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusDanger
                            )
                        }
                    }
                }
            }

            // Action Buttons
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (alert.parsedStatus != AlertStatus.SENT && alert.parsedStatus != AlertStatus.CANCELLED_OWNER) {
                        Button(
                            onClick = { onRetrySend(alert.id) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_send_email_button")
                        ) {
                            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Envoyer e-mail")
                        }
                    }
                    OutlinedButton(
                        onClick = { EvidenceShareHelper.shareAlert(context, alert) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_share_action_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Partager")
                    }
                }
            }

            // Photos
            val photos = buildList {
                alert.frontPhotoPath?.let { add("Caméra avant (prise 1)" to it) }
                alert.extraFrontPhotoPath?.let { add("Caméra avant (prise 2)" to it) }
                alert.rearPhotoPath?.let { add("Caméra arrière (environnement)" to it) }
            }.filter { File(it.second).exists() }

            if (photos.isNotEmpty()) {
                item { SectionHeader(title = "Photographies capturées") }
                photos.forEach { (label, path) ->
                    item(key = path) {
                        TacticalCard {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(text = label, style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(8.dp))
                                AsyncImage(
                                    model = File(path),
                                    contentDescription = label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 3f)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                        }
                    }
                }
            }

            // Video
            if (!alert.videoPath.isNullOrBlank() && File(alert.videoPath).exists()) {
                item {
                    SectionHeader(title = "Vidéo de sécurité")
                    TacticalCard(
                        onClick = { EvidenceShareHelper.openVideoExternally(context, alert.videoPath) },
                        modifier = Modifier.testTag("detail_play_video_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!alert.videoThumbnailPath.isNullOrBlank() && File(alert.videoThumbnailPath).exists()) {
                                    AsyncImage(
                                        model = File(alert.videoThumbnailPath),
                                        contentDescription = "Miniature vidéo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Lire la vidéo",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Vidéo ${alert.videoDurationSeconds}s · ${if (alert.audioIncluded) "Audio inclus" else "Sans audio"}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Appuyez pour lire avec le lecteur vidéo Android.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // GPS
            item {
                SectionHeader(title = "Position GPS")
                TacticalCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (alert.hasLocation) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = StatusInfo)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = Formatters.coordinates(alert.latitude!!, alert.longitude!!),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StatusInfo
                                )
                            }
                            Text(
                                text = "Précision : ±${"%.1f".format(alert.accuracyMeters ?: 0f)} m",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "Source : ${alert.locationSource ?: "Android Location"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            alert.mapsUrl?.let { url ->
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { EvidenceShareHelper.openMapsLink(context, url) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("detail_open_maps_button")
                                ) {
                                    Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ouvrir dans Google Maps")
                                }
                            }
                        } else {
                            Text(
                                text = "Aucune position GPS enregistrée pour cette alerte.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // SIM Details
            item {
                SectionHeader(title = "Informations SIM disponibles")
                TacticalCard {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Filled.SimCard, contentDescription = null, tint = StatusArmed)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = alert.simDetails ?: "Non disponibles.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Diagnostics
            if (!alert.diagnosticNote.isNullOrBlank()) {
                item {
                    InfoBannerCard(
                        icon = Icons.Filled.Warning,
                        title = "Diagnostic système",
                        body = alert.diagnosticNote,
                        accentColor = StatusWarning
                    )
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (showDeleteConfirm && alert != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Supprimer cette alerte ?") },
            text = { Text("Les photos, la vidéo et les métadonnées associées seront définitivement supprimées du téléphone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(alert)
                        onBack()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusDanger),
                    modifier = Modifier.testTag("detail_confirm_delete_button")
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Annuler")
                }
            }
        )
    }
}
