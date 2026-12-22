package com.example.security

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.db.AlertEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object EvidenceShareHelper {

    fun shareAlert(context: Context, alert: AlertEntity) {
        val uris = ArrayList<Uri>()
        listOfNotNull(
            alert.frontPhotoPath,
            alert.extraFrontPhotoPath,
            alert.rearPhotoPath,
            alert.videoPath
        ).forEach { path ->
            val file = File(path)
            if (file.exists()) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                uris.add(uri)
            }
        }

        val formattedDate = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)
            .format(Date(alert.timestampMillis))
        val text = buildString {
            appendLine("ALERTE SENTINELLE : ${alert.parsedEventType.label}")
            appendLine("Date : $formattedDate")
            if (alert.hasLocation) {
                appendLine("GPS : ${alert.latitude}, ${alert.longitude} (±${alert.accuracyMeters?.toInt() ?: 0} m)")
                alert.mapsUrl?.let { appendLine("Carte : $it") }
            } else {
                appendLine("GPS : non disponible")
            }
            if (!alert.simDetails.isNullOrBlank()) {
                appendLine("\nSIM :\n${alert.simDetails}")
            }
        }

        val intent = if (uris.isEmpty()) {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Alerte Sentinelle — ${alert.parsedEventType.shortLabel}")
                putExtra(Intent.EXTRA_TEXT, text)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putExtra(Intent.EXTRA_SUBJECT, "Alerte Sentinelle — ${alert.parsedEventType.shortLabel}")
                putExtra(Intent.EXTRA_TEXT, text)
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        val chooser = Intent.createChooser(intent, "Partager les preuves de l'alerte").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openMapsLink(context: Context, mapsUrl: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(mapsUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openVideoExternally(context: Context, videoPath: String) {
        val file = File(videoPath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
