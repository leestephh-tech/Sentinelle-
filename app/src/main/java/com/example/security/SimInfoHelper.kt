package com.example.security

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.example.data.model.SimSnapshot
import java.security.MessageDigest

/**
 * Reads only Android-authorized SIM metadata (no privileged ICCID/IMSI/phone number claims).
 */
object SimInfoHelper {

    @SuppressLint("MissingPermission")
    fun readSnapshot(context: Context): SimSnapshot {
        val tm = context.getSystemService(TelephonyManager::class.java)
        val simStateLabel = when (tm?.simState) {
            TelephonyManager.SIM_STATE_READY -> "Prête"
            TelephonyManager.SIM_STATE_ABSENT -> "Absente"
            TelephonyManager.SIM_STATE_PIN_REQUIRED -> "Code PIN requis"
            TelephonyManager.SIM_STATE_PUK_REQUIRED -> "Code PUK requis"
            TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "Verrouillée réseau"
            TelephonyManager.SIM_STATE_NOT_READY -> "En initialisation"
            else -> "Indéterminée"
        }

        val networkCarrier = tm?.networkOperatorName?.takeIf { it.isNotBlank() }
            ?: tm?.simOperatorName?.takeIf { it.isNotBlank() }
        val countryIso = tm?.simCountryIso?.takeIf { it.isNotBlank() }?.uppercase()
            ?: tm?.networkCountryIso?.takeIf { it.isNotBlank() }?.uppercase()
        val mccMnc = tm?.simOperator?.takeIf { it.isNotBlank() }

        val hasPermission = PermissionHelper.hasPhoneState(context)
        val subDetails = mutableListOf<String>()
        val fingerprintParts = mutableListOf<String>()
        var slotCount = 0

        if (hasPermission) {
            val sm = context.getSystemService(SubscriptionManager::class.java)
            val activeSubs = runCatching { sm?.activeSubscriptionInfoList }.getOrNull().orEmpty()
            slotCount = activeSubs.size
            activeSubs.sortedBy { it.simSlotIndex }.forEach { sub ->
                val carrier = sub.carrierName?.toString()?.takeIf { it.isNotBlank() }
                val display = sub.displayName?.toString()?.takeIf { it.isNotBlank() }
                val iso = sub.countryIso?.takeIf { it.isNotBlank() }?.uppercase()
                val mcc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    sub.mccString.orEmpty()
                } else {
                    ""
                }
                val mnc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    sub.mncString.orEmpty()
                } else {
                    ""
                }
                val slotLine = buildString {
                    append("Slot ${sub.simSlotIndex + 1} : ")
                    append(carrier ?: display ?: "Opérateur inconnu")
                    if (!iso.isNullOrBlank()) append(" ($iso)")
                    if (mcc.isNotBlank() || mnc.isNotBlank()) append(" [$mcc-$mnc]")
                }
                subDetails.add(slotLine)
                fingerprintParts.add("${sub.simSlotIndex}|${sub.subscriptionId}|$carrier|$iso|$mcc$mnc")
            }
        }

        if (fingerprintParts.isEmpty()) {
            fingerprintParts.add("$simStateLabel|${networkCarrier.orEmpty()}|${countryIso.orEmpty()}|${mccMnc.orEmpty()}")
        }

        val fingerprint = sha256(fingerprintParts.joinToString(";")).take(16)
        val detailsText = buildString {
            append("État SIM : $simStateLabel\n")
            if (subDetails.isNotEmpty()) {
                subDetails.forEach { append("• $it\n") }
            } else {
                append("Opérateur : ${networkCarrier ?: "Non disponible"}\n")
                append("Pays ISO : ${countryIso ?: "Non disponible"}\n")
                if (!mccMnc.isNullOrBlank()) append("MCC/MNC : $mccMnc\n")
            }
            if (!hasPermission) {
                append("Autorisation Téléphone absente : informations limitées.")
            } else {
                append("Note Android 15 : le numéro de téléphone, ICCID et IMSI sont masqués sans privilège opérateur.")
            }
        }.trim()

        return SimSnapshot(
            stateLabel = simStateLabel,
            carrierName = networkCarrier,
            displayName = subDetails.firstOrNull(),
            countryIso = countryIso,
            mccMnc = mccMnc,
            slotCount = slotCount,
            fingerprint = fingerprint,
            detailsText = detailsText,
            permissionGranted = hasPermission
        )
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
