package com.example.security

import android.Manifest
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

data class SecurityReadiness(
    val cameraGranted: Boolean,
    val audioGranted: Boolean,
    val locationGranted: Boolean,
    val fineLocationGranted: Boolean,
    val phoneStateGranted: Boolean,
    val notificationsGranted: Boolean,
    val deviceAdminActive: Boolean,
    val batteryUnrestricted: Boolean,
    val networkAvailable: Boolean
) {
    val scorePercent: Int
        get() {
            val checks = listOf(
                cameraGranted,
                audioGranted,
                locationGranted,
                phoneStateGranted,
                notificationsGranted,
                deviceAdminActive,
                batteryUnrestricted
            )
            val passed = checks.count { it }
            return (passed * 100) / checks.size
        }

    val missingCount: Int
        get() = listOf(
            cameraGranted,
            audioGranted,
            locationGranted,
            phoneStateGranted,
            notificationsGranted,
            deviceAdminActive,
            batteryUnrestricted
        ).count { !it }
}

object PermissionHelper {

    fun deviceAdminComponent(context: Context): ComponentName =
        ComponentName(context, SentinelleDeviceAdminReceiver::class.java)

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return false
        return dpm.isAdminActive(deviceAdminComponent(context))
    }

    fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun hasCamera(context: Context): Boolean = isGranted(context, Manifest.permission.CAMERA)

    fun hasAudio(context: Context): Boolean = isGranted(context, Manifest.permission.RECORD_AUDIO)

    fun hasFineLocation(context: Context): Boolean =
        isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasAnyLocation(context: Context): Boolean =
        hasFineLocation(context) || isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasPhoneState(context: Context): Boolean =
        isGranted(context, Manifest.permission.READ_PHONE_STATE)

    fun hasNotifications(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun readiness(context: Context): SecurityReadiness = SecurityReadiness(
        cameraGranted = hasCamera(context),
        audioGranted = hasAudio(context),
        locationGranted = hasAnyLocation(context),
        fineLocationGranted = hasFineLocation(context),
        phoneStateGranted = hasPhoneState(context),
        notificationsGranted = hasNotifications(context),
        deviceAdminActive = isDeviceAdminActive(context),
        batteryUnrestricted = isIgnoringBatteryOptimizations(context),
        networkAvailable = isNetworkConnected(context)
    )

    fun requiredRuntimePermissions(): Array<String> = buildList {
        add(Manifest.permission.CAMERA)
        add(Manifest.permission.RECORD_AUDIO)
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    fun buildDeviceAdminIntent(context: Context): Intent =
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, deviceAdminComponent(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Sentinelle utilise cette autorisation officielle uniquement pour détecter les échecs de code PIN, mot de passe ou schéma sur l'écran de verrouillage Android."
            )
        }

    fun removeDeviceAdmin(context: Context) {
        val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return
        runCatching { dpm.removeActiveAdmin(deviceAdminComponent(context)) }
    }

    @SuppressLint("BatteryLife")
    fun buildBatteryOptimizationIntent(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    fun buildAppSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    fun buildLocationSettingsIntent(): Intent =
        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)

    fun buildSecuritySettingsIntent(): Intent =
        Intent(Settings.ACTION_SECURITY_SETTINGS)
}
