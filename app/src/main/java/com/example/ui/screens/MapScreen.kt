package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.AlertEntity
import com.example.security.EvidenceShareHelper
import com.example.ui.SentinelleUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.Formatters
import com.example.ui.components.SentinelleTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.components.eventColor
import com.example.ui.theme.StatusInfo
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Interactive offline-ready tactical coordinate map built with native Compose Canvas.
 * Requires no external map API key and plots every alert GPS position with accuracy radius.
 */
@Composable
fun MapScreen(
    uiState: SentinelleUiState,
    onFetchLocation: () -> Unit,
    onOpenAlertDetail: (Long) -> Unit
) {
    val context = LocalContext.current
    val geoAlerts = remember(uiState.alerts) {
        uiState.alerts.filter { it.hasLocation }
    }
    var selectedAlert by remember(geoAlerts) {
        mutableStateOf<AlertEntity?>(geoAlerts.firstOrNull())
    }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }

    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SentinelleTopBar(
            title = "Carte des positions",
            subtitle = "${geoAlerts.size} position(s) GPS · Fonctionne hors connexion"
        )

        if (geoAlerts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyStateCard(
                        icon = Icons.Filled.LocationOff,
                        title = "Aucune coordonnée GPS enregistrée",
                        description = "Lancez une capture de test ou relevez votre position actuelle pour visualiser vos alertes sur la carte tactique hors connexion."
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onFetchLocation,
                        modifier = Modifier.testTag("map_empty_fetch_location_button")
                    ) {
                        Icon(Icons.Filled.MyLocation, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Relever ma position")
                    }
                }
            }
            return@Column
        }

        // Map Bounds Calculation
        val minLat = geoAlerts.minOf { it.latitude!! }
        val maxLat = geoAlerts.maxOf { it.latitude!! }
        val minLon = geoAlerts.minOf { it.longitude!! }
        val maxLon = geoAlerts.maxOf { it.longitude!! }
        val centerLat = (minLat + maxLat) / 2.0
        val centerLon = (minLon + maxLon) / 2.0
        val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.2)
        val latSpan = max(maxLat - minLat, 0.004) * 1.45
        val lonSpan = max((maxLon - minLon) * cosLat, 0.004) * 1.45

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(MaterialTheme.shapes.large)
                .background(surfaceBg)
        ) {
            var plottedPoints by remember { mutableStateOf<List<Pair<AlertEntity, Offset>>>(emptyList()) }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            zoom = (zoom * zoomChange).coerceIn(0.6f, 6f)
                            pan += panChange
                        }
                    }
                    .pointerInput(geoAlerts, zoom, pan) {
                        detectTapGestures { tap ->
                            val closest = plottedPoints.minByOrNull { (_, pos) ->
                                hypot(pos.x - tap.x, pos.y - tap.y)
                            }
                            if (closest != null && hypot(closest.second.x - tap.x, closest.second.y - tap.y) < 60f) {
                                selectedAlert = closest.first
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val baseScale = min(w / lonSpan.toFloat(), h / latSpan.toFloat()) * zoom

                // Background tactical coordinate grid
                val gridStep = 60.dp.toPx()
                val startX = (pan.x % gridStep + gridStep) % gridStep
                val startY = (pan.y % gridStep + gridStep) % gridStep
                var gx = startX
                while (gx < w) {
                    drawLine(
                        color = gridColor,
                        start = Offset(gx, 0f),
                        end = Offset(gx, h),
                        strokeWidth = 1.dp.toPx()
                    )
                    gx += gridStep
                }
                var gy = startY
                while (gy < h) {
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1.dp.toPx()
                    )
                    gy += gridStep
                }

                // Crosshair center
                val centerOffset = Offset(w / 2f + pan.x, h / 2f + pan.y)
                drawLine(
                    color = StatusInfo.copy(alpha = 0.25f),
                    start = Offset(centerOffset.x - 16.dp.toPx(), centerOffset.y),
                    end = Offset(centerOffset.x + 16.dp.toPx(), centerOffset.y),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = StatusInfo.copy(alpha = 0.25f),
                    start = Offset(centerOffset.x, centerOffset.y - 16.dp.toPx()),
                    end = Offset(centerOffset.x, centerOffset.y + 16.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )

                // Plot polyline connecting alerts chronologically
                val chronological = geoAlerts.sortedBy { it.timestampMillis }
                val pts = chronological.map { alert ->
                    val dx = ((alert.longitude!! - centerLon) * cosLat).toFloat() * baseScale
                    val dy = -(alert.latitude!! - centerLat).toFloat() * baseScale
                    alert to Offset(w / 2f + dx + pan.x, h / 2f + dy + pan.y)
                }
                plottedPoints = pts

                if (pts.size >= 2) {
                    for (i in 0 until pts.lastIndex) {
                        drawLine(
                            color = StatusInfo.copy(alpha = 0.45f),
                            start = pts[i].second,
                            end = pts[i + 1].second,
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                        )
                    }
                }

                // Draw accuracy circles & markers
                pts.forEach { (alert, pos) ->
                    val color = eventColor(alert.parsedEventType)
                    val isSelected = selectedAlert?.id == alert.id
                    val radiusPx = ((alert.accuracyMeters ?: 20f) / 111_000f * baseScale)
                        .coerceIn(14.dp.toPx(), 64.dp.toPx())

                    drawCircle(
                        color = color.copy(alpha = if (isSelected) 0.22f else 0.10f),
                        radius = radiusPx,
                        center = pos
                    )
                    drawCircle(
                        color = color.copy(alpha = 0.5f),
                        radius = radiusPx,
                        center = pos,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = if (isSelected) 12.dp.toPx() else 9.dp.toPx(),
                        center = pos
                    )
                    drawCircle(
                        color = color,
                        radius = if (isSelected) 9.dp.toPx() else 6.dp.toPx(),
                        center = pos
                    )
                }
            }

            // Zoom Controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = { zoom = (zoom * 1.4f).coerceAtMost(6f) },
                    modifier = Modifier.testTag("map_zoom_in_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Zoom avant")
                }
                SmallFloatingActionButton(
                    onClick = { zoom = (zoom / 1.4f).coerceAtLeast(0.6f) },
                    modifier = Modifier.testTag("map_zoom_out_button")
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Zoom arrière")
                }
                SmallFloatingActionButton(
                    onClick = {
                        zoom = 1f
                        pan = Offset.Zero
                    },
                    modifier = Modifier.testTag("map_reset_button")
                ) {
                    Icon(Icons.Filled.CenterFocusStrong, contentDescription = "Recentrer")
                }
            }

            // Coordinate legend pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                StatusPill(
                    text = "Zoom %.1fx".format(zoom),
                    color = StatusInfo
                )
            }
        }

        // Selected Alert Sheet
        selectedAlert?.let { alert ->
            TacticalCard(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("map_selected_alert_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(eventColor(alert.parsedEventType))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = alert.parsedEventType.shortLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = Formatters.shortDate(alert.timestampMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = Formatters.coordinates(alert.latitude!!, alert.longitude!!) +
                            "  (±${alert.accuracyMeters?.toInt() ?: 0} m)",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusInfo
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onOpenAlertDetail(alert.id) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("map_open_detail_button")
                        ) {
                            Text("Voir les preuves")
                        }
                        OutlinedButton(
                            onClick = {
                                alert.mapsUrl?.let { EvidenceShareHelper.openMapsLink(context, it) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("map_open_google_maps_button")
                        ) {
                            Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Google Maps")
                        }
                    }
                }
            }
        }
    }
}
