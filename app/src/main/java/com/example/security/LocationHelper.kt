package com.example.security

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import com.example.data.model.LocationSnapshot
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Single-shot location resolver using Google Play Services FusedLocationProviderClient
 * with fallback to cached lastLocation and platform LocationManager.
 * Never performs continuous background tracking.
 */
object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun fetchSingleLocation(
        context: Context,
        timeoutMillis: Long = 10_000L
    ): LocationSnapshot? {
        if (!PermissionHelper.hasAnyLocation(context)) return null

        val fused = LocationServices.getFusedLocationProviderClient(context)
        val priority = if (PermissionHelper.hasFineLocation(context)) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        val current = withTimeoutOrNull(timeoutMillis) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                runCatching {
                    fused.getCurrentLocation(priority, cts.token)
                        .addOnSuccessListener { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        if (current != null) {
            return current.toSnapshot("GPS / FusedLocation (en direct)")
        }

        val fusedLast = withTimeoutOrNull(3_000L) {
            suspendCancellableCoroutine<Location?> { cont ->
                runCatching {
                    fused.lastLocation
                        .addOnSuccessListener { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        if (fusedLast != null) {
            return fusedLast.toSnapshot("Dernière position FusedLocation")
        }

        return readPlatformLastKnown(context)
    }

    @SuppressLint("MissingPermission")
    private fun readPlatformLastKnown(context: Context): LocationSnapshot? {
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (PermissionHelper.hasFineLocation(context)) add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        var best: Location? = null
        providers.forEach { provider ->
            runCatching {
                val candidate = lm.getLastKnownLocation(provider)
                if (candidate != null && (best == null || candidate.time > best!!.time)) {
                    best = candidate
                }
            }
        }
        return best?.toSnapshot("Dernière position connue (${best?.provider ?: "système"})")
    }

    fun isLocationServiceEnabled(context: Context): Boolean {
        val lm = context.getSystemService(LocationManager::class.java) ?: return false
        return runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    private fun Location.toSnapshot(source: String): LocationSnapshot = LocationSnapshot(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = if (hasAccuracy()) accuracy else 0f,
        timestampMillis = if (time > 0L) time else System.currentTimeMillis(),
        source = source
    )
}
