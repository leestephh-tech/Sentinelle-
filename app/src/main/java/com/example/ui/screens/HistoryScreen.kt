package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.AlertEntity
import com.example.data.model.AlertEventType
import com.example.data.model.AlertStatus
import com.example.ui.SentinelleUiState
import com.example.ui.components.AlertStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.Formatters
import com.example.ui.components.SentinelleTopBar
import com.example.ui.components.TacticalCard
import com.example.ui.components.eventColor
import com.example.ui.components.eventIcon
import com.example.ui.theme.StatusInfo
import java.io.File

private enum class HistoryFilter(val label: String) {
    ALL("Toutes"),
    FAILED_UNLOCK("Échecs"),
    SIM("SIM"),
    BOOT("Démarrage"),
    PENDING("En attente")
}

@Composable
fun HistoryScreen(
    uiState: SentinelleUiState,
    onRetryPending: () -> Unit,
    onOpenAlertDetail: (Long) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }

    val filtered = remember(uiState.alerts, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> uiState.alerts
            HistoryFilter.FAILED_UNLOCK -> uiState.alerts.filter { it.parsedEventType == AlertEventType.FAILED_UNLOCK }
            HistoryFilter.SIM -> uiState.alerts.filter { it.parsedEventType == AlertEventType.SIM_CHANGED }
            HistoryFilter.BOOT -> uiState.alerts.filter { it.parsedEventType == AlertEventType.DEVICE_BOOT }
            HistoryFilter.PENDING -> uiState.alerts.filter {
                it.parsedStatus == AlertStatus.PENDING_OFFLINE ||
                    it.parsedStatus == AlertStatus.FAILED_SEND ||
                    it.parsedStatus == AlertStatus.PENDING_DELAY
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SentinelleTopBar(
            title = "Historique",
            subtitle = "${uiState.alerts.size} / ${uiState.settings.maxAlertsStored} alertes locales · ${Formatters.storageSize(uiState.storageBytes)}",
            actions = {
                if (uiState.pendingAlertsCount > 0) {
                    IconButton(
                        onClick = onRetryPending,
                        modifier = Modifier.testTag("history_retry_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = "Renvoyer les alertes en attente"
                        )
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HistoryFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) },
                    modifier = Modifier.testTag("history_filter_${filter.name}")
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = "Aucune alerte correspondante",
                    description = "Les preuves locales (photos, vidéo 20s, position GPS et infos SIM) seront conservées ici jusqu'à ${uiState.settings.maxAlertsStored} entrées."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { alert ->
                    HistoryAlertCard(
                        alert = alert,
                        onClick = { onOpenAlertDetail(alert.id) }
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun HistoryAlertCard(
    alert: AlertEntity,
    onClick: () -> Unit
) {
    val type = alert.parsedEventType
    val color = eventColor(type)
    val thumbPath = alert.frontPhotoPath ?: alert.videoThumbnailPath ?: alert.rearPhotoPath

    TacticalCard(
        onClick = onClick,
        modifier = Modifier.testTag("history_alert_card_${alert.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (thumbPath != null && File(thumbPath).exists()) {
                    AsyncImage(
                        model = File(thumbPath),
                        contentDescription = "Miniature de preuve",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = eventIcon(type),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = type.shortLabel,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = Formatters.dateTime(alert.timestampMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AlertStatusBadge(status = alert.parsedStatus)
                    if (!alert.frontPhotoPath.isNullOrBlank() || !alert.rearPhotoPath.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = "Photos",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    if (!alert.videoPath.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = "Vidéo",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    if (alert.hasLocation) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = "GPS",
                            tint = StatusInfo,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
