package com.example.ui.screens

import android.os.Build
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.components.SectionHeader
import com.example.ui.components.SentinelleTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.StatusArmed
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusWarning

@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SentinelleTopBar(
            title = "À propos de Sentinelle",
            subtitle = "Version 1.0 · Indépendante & 100 % gratuite",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TacticalCard(borderColor = StatusArmed.copy(alpha = 0.4f)) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = StatusArmed,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Sentinelle Antivol", style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    "Aucune publicité · Aucun abonnement · Tout débloqué",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusArmed
                                )
                            }
                        }
                        Text(
                            text = "Application native Kotlin / Jetpack Compose entièrement indépendante, développée exclusivement avec les API officielles Android. Toutes les fonctions avancées (caméra avant multi-prises, caméra arrière, vidéo 20s avec son, GPS, détection SIM, alerte au démarrage, historique 50 alertes et file hors connexion WorkManager) sont incluses gratuitement.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                SectionHeader(title = "Compatibilité de cet appareil")
                TacticalCard {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = StatusInfo)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${Build.MANUFACTURER} ${Build.MODEL}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · Optimisé Motorola Edge 2022 / Android 15",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(text = "Sans root", color = StatusArmed)
                    }
                }
            }

            item {
                SectionHeader(title = "Faisabilité & limitations Android 15")
                TacticalCard {
                    Column {
                        FeasibilityRow(
                            title = "Échec PIN / Mot de passe / Schéma",
                            detail = "API officielle DeviceAdminReceiver (activation manuelle requise). Ne remplace pas le verrouillage natif.",
                            isFull = true
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FeasibilityRow(
                            title = "Échec biométrique (empreinte / visage)",
                            detail = "Non transmis par Android à onPasswordFailed pour des raisons de sécurité OS.",
                            isFull = false
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FeasibilityRow(
                            title = "Caméra & micro en arrière-plan",
                            detail = "Implémentés avec CameraX et service de premier plan. Android 15 affiche toujours le voyant vert de confidentialité et peut limiter certains lancements en arrière-plan.",
                            isFull = false
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FeasibilityRow(
                            title = "Localisation GPS ponctuelle",
                            detail = "FusedLocationProviderClient + repli dernière position connue. Pas de suivi continu.",
                            isFull = true
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FeasibilityRow(
                            title = "Détection de changement de SIM",
                            detail = "Compare l'opérateur et l'empreinte d'abonnement autorisée. Le numéro de téléphone, ICCID et IMSI restent masqués sans privilège opérateur.",
                            isFull = false
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FeasibilityRow(
                            title = "Redémarrage (Direct Boot)",
                            detail = "LOCKED_BOOT_COMPLETED enregistre un marqueur avant déverrouillage. La caméra et le stockage chiffré ne deviennent accessibles qu'après le premier déverrouillage.",
                            isFull = false
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FeasibilityRow(
                            title = "E-mail hors connexion & historique 50",
                            detail = "Room Database locale + WorkManager avec reprise automatique dès retour du réseau et déduplication.",
                            isFull = true
                        )
                    }
                }
            }

            item {
                SectionHeader(title = "Confidentialité")
                TacticalCard {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = StatusArmed)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Toutes vos photos, vidéos et métadonnées restent dans le stockage interne privé de Sentinelle (exclues de la sauvegarde cloud Android). Le mot de passe d'application SMTP est chiffré localement par Android Keystore (AES-256-GCM). Aucun serveur tiers n'est utilisé.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun FeasibilityRow(
    title: String,
    detail: String,
    isFull: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (isFull) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = if (isFull) StatusArmed else StatusWarning,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
