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
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.security.EvidenceShareHelper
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

@Composable
fun LocationScreen(
    uiState: SentinelleUiState,
    onBack: () -> Unit,
    onToggleLocation: (Boolean) -> Unit,
    onFetchLocation: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onNavigateToMap: () -> Unit
) {
    val context = LocalContext.current
    val lastLoc = uiState.lastManualLocation ?: uiState.alerts.firstOrNull { it.hasLocation }?.let {
        com.example.data.model.LocationSnapshot(
            latitude = it.latitude!!,
            longitude = it.longitude!!,
            accuracyMeters = it.accuracyMeters ?: 0f,
            timestampMillis = it.locationTimestampMillis ?: it.timestampMillis,
            source = it.locationSource ?: "Dernière alerte"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SentinelleTopBar(
            title = "Localisation GPS",
            subtitle = "Capture ponctuelle sans suivi continu",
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
                        icon = Icons.Filled.LocationOn,
                        title = "Joindre la position aux alertes",
                        subtitle = "Latitude, longitude, précision et lien Google Maps.",
                        checked = uiState.settings.locationEnabled,
                        onCheckedChange = onToggleLocation,
                        testTag = "location_enabled_switch",
                        accentColor = StatusInfo
                    )
                }
            }

            // GPS Readiness
            item {
                SectionHeader(title = "État du capteur")
                TacticalCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Autorisation localisation", style = MaterialTheme.typography.titleSmall)
                            StatusPill(
                                text = when {
                                    uiState.readiness.fineLocationGranted -> "Haute précision"
                                    uiState.readiness.locationGranted -> "Approximative"
                                    else -> "Refusée"
                                },
                                color = if (uiState.readiness.locationGranted) StatusArmed else StatusWarning
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Service GPS système", style = MaterialTheme.typography.titleSmall)
                            StatusPill(
                                text = if (uiState.locationServicesEnabled) "Activé" else "Désactivé",
                                color = if (uiState.locationServicesEnabled) StatusArmed else StatusWarning
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!uiState.readiness.locationGranted) {
                                Button(
                                    onClick = onRequestPermissions,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("location_request_perm_button")
                                ) {
                                    Text("Autoriser")
                                }
                            }
                            if (!uiState.locationServicesEnabled) {
                                OutlinedButton(
                                    onClick = onOpenLocationSettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("location_open_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Activer GPS")
                                }
                            }
                        }
                    }
                }
            }

            // Test Live Fix
            item {
                Button(
                    onClick = onFetchLocation,
                    enabled = !uiState.isFetchingLocation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("location_fetch_now_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    if (uiState.isFetchingLocation) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Recherche du signal GPS…")
                    } else {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Obtenir ma position actuelle")
                    }
                }
            }

            // Coordinates Result
            item {
                SectionHeader(title = "Dernière position enregistrée")
                TacticalCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (lastLoc != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.GpsFixed,
                                    contentDescription = null,
                                    tint = StatusArmed
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = Formatters.coordinates(lastLoc.latitude, lastLoc.longitude),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StatusArmed
                                )
                            }
                            Text(
                                text = "Précision : ±${"%.1f".format(lastLoc.accuracyMeters)} m",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "Source : ${lastLoc.source}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Horodatage : ${Formatters.dateTime(lastLoc.timestampMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = lastLoc.mapsUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusInfo
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { EvidenceShareHelper.openMapsLink(context, lastLoc.mapsUrl) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("location_open_maps_button")
                                ) {
                                    Text("Google Maps")
                                }
                                OutlinedButton(
                                    onClick = onNavigateToMap,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("location_open_internal_map_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Map,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Carte locale")
                                }
                            }
                        } else {
                            Text(
                                text = "Aucune position encore relevée. Appuyez sur « Obtenir ma position actuelle » pour tester le GPS.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                InfoBannerCard(
                    icon = Icons.Filled.PrivacyTip,
                    title = "Respect de votre batterie et vie privée",
                    body = "Sentinelle ne vous suit jamais en continu en arrière-plan. Une seule requête GPS est exécutée au moment exact d'une alerte (avec repli sur la dernière position connue si le signal manque).",
                    accentColor = StatusArmed
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
