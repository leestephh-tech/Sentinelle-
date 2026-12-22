package com.example.security

import android.util.Base64
import com.example.data.db.AlertEntity
import com.example.data.model.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

sealed class EmailSendResult {
    data object Success : EmailSendResult()
    data class Failure(val reason: String) : EmailSendResult()
}

/**
 * Self-contained RFC 5321 SMTP client supporting SSL/TLS (465) and STARTTLS (587)
 * with AUTH LOGIN and MIME multipart attachments. No third-party credentials embedded.
 */
object SmtpEmailSender {

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val MAX_TOTAL_ATTACHMENT_BYTES = 18L * 1024L * 1024L

    suspend fun sendTestEmail(
        settings: AppSettings,
        smtpPassword: String
    ): EmailSendResult = withContext(Dispatchers.IO) {
        val validation = validateConfig(settings, smtpPassword)
        if (validation != null) return@withContext EmailSendResult.Failure(validation)

        val dateStr = formatDate(System.currentTimeMillis())
        val body = buildString {
            appendLine("Bonjour,")
            appendLine()
            appendLine("Ceci est un e-mail de test envoyé par votre application Sentinelle Antivol.")
            appendLine("Date : $dateStr")
            appendLine("Serveur SMTP : ${settings.smtpHost}:${settings.smtpPort}")
            appendLine("Chiffrement : ${if (settings.smtpUseSsl) "SSL/TLS direct" else "STARTTLS"}")
            appendLine()
            appendLine("Votre configuration d'alerte e-mail fonctionne correctement.")
        }

        sendRawMimeEmail(
            host = settings.smtpHost,
            port = settings.smtpPort,
            useSsl = settings.smtpUseSsl,
            username = settings.smtpUsername,
            password = smtpPassword,
            fromEmail = settings.smtpUsername,
            toEmail = settings.recipientEmail,
            subject = "Sentinelle : test de configuration e-mail réussi",
            textBody = body,
            attachments = emptyList()
        )
    }

    suspend fun sendAlertEmail(
        alert: AlertEntity,
        settings: AppSettings,
        smtpPassword: String
    ): EmailSendResult = withContext(Dispatchers.IO) {
        val validation = validateConfig(settings, smtpPassword)
        if (validation != null) return@withContext EmailSendResult.Failure(validation)

        val body = buildAlertBody(alert)
        val candidates = buildList {
            alert.frontPhotoPath?.let { add(Triple("photo_avant.jpg", "image/jpeg", File(it))) }
            alert.extraFrontPhotoPath?.let { add(Triple("photo_avant_2.jpg", "image/jpeg", File(it))) }
            alert.rearPhotoPath?.let { add(Triple("photo_arriere.jpg", "image/jpeg", File(it))) }
            alert.videoPath?.let { add(Triple("video_securite.mp4", "video/mp4", File(it))) }
        }.filter { it.third.exists() && it.third.length() > 0L }

        val attachments = mutableListOf<Triple<String, String, File>>()
        val skippedLargeFiles = mutableListOf<String>()
        var accumulatedBytes = 0L
        candidates.forEach { entry ->
            val len = entry.third.length()
            if (accumulatedBytes + len <= MAX_TOTAL_ATTACHMENT_BYTES) {
                attachments.add(entry)
                accumulatedBytes += len
            } else {
                skippedLargeFiles.add("${entry.first} (${len / 1024} Ko)")
            }
        }

        val finalBody = if (skippedLargeFiles.isNotEmpty()) {
            body + "\n\nPièces jointes trop volumineuses conservées en local : ${skippedLargeFiles.joinToString(", ")}."
        } else {
            body
        }

        sendRawMimeEmail(
            host = settings.smtpHost,
            port = settings.smtpPort,
            useSsl = settings.smtpUseSsl,
            username = settings.smtpUsername,
            password = smtpPassword,
            fromEmail = settings.smtpUsername,
            toEmail = settings.recipientEmail,
            subject = "ALERTE SENTINELLE — ${alert.parsedEventType.shortLabel}",
            textBody = finalBody,
            attachments = attachments
        )
    }

    fun validateConfig(settings: AppSettings, smtpPassword: String): String? {
        if (settings.recipientEmail.isBlank() || !settings.recipientEmail.contains("@")) {
            return "Adresse e-mail destinataire invalide."
        }
        if (settings.smtpHost.isBlank()) {
            return "Serveur SMTP manquant."
        }
        if (settings.smtpUsername.isBlank()) {
            return "Identifiant SMTP manquant."
        }
        if (smtpPassword.isBlank()) {
            return "Mot de passe d'application SMTP non configuré."
        }
        return null
    }

    private fun buildAlertBody(alert: AlertEntity): String = buildString {
        appendLine("ALERTE DE SÉCURITÉ — SENTINELLE ANTIVOL")
        appendLine("=========================================")
        appendLine("Événement : ${alert.parsedEventType.label}")
        appendLine("Date et heure : ${formatDate(alert.timestampMillis)}")
        appendLine("Statut local : ${alert.parsedStatus.label}")
        appendLine()
        appendLine("LOCALISATION GPS")
        appendLine("----------------")
        if (alert.hasLocation) {
            appendLine("Latitude : ${alert.latitude}")
            appendLine("Longitude : ${alert.longitude}")
            appendLine("Précision : ${alert.accuracyMeters?.let { "%.1f m".format(it) } ?: "N/A"}")
            appendLine("Source : ${alert.locationSource ?: "Android Location"}")
            alert.mapsUrl?.let { appendLine("Google Maps : $it") }
        } else {
            appendLine("Position GPS indisponible au moment de l'événement.")
        }
        appendLine()
        appendLine("INFORMATIONS SIM DISPONIBLES")
        appendLine("----------------------------")
        appendLine(alert.simDetails ?: "Aucune information SIM disponible.")
        if (!alert.diagnosticNote.isNullOrBlank()) {
            appendLine()
            appendLine("DIAGNOSTIC SYSTÈME")
            appendLine("------------------")
            appendLine(alert.diagnosticNote)
        }
    }

    private fun sendRawMimeEmail(
        host: String,
        port: Int,
        useSsl: Boolean,
        username: String,
        password: String,
        fromEmail: String,
        toEmail: String,
        subject: String,
        textBody: String,
        attachments: List<Triple<String, String, File>>
    ): EmailSendResult {
        var socket: Socket? = null
        return try {
            val baseSocket = if (useSsl) {
                (SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket()
            } else {
                Socket()
            }
            socket = baseSocket
            baseSocket.connect(InetSocketAddress(host.trim(), port), CONNECT_TIMEOUT_MS)
            baseSocket.soTimeout = READ_TIMEOUT_MS

            var reader = BufferedReader(InputStreamReader(baseSocket.getInputStream(), Charsets.UTF_8))
            var writer = BufferedWriter(OutputStreamWriter(baseSocket.getOutputStream(), Charsets.UTF_8))

            expectCode(reader, listOf(220))
            sendCommand(writer, "EHLO sentinelle.local")
            expectCode(reader, listOf(250))

            if (!useSsl) {
                sendCommand(writer, "STARTTLS")
                expectCode(reader, listOf(220))
                val sslSocket = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                    .createSocket(baseSocket, host.trim(), port, true) as SSLSocket
                sslSocket.soTimeout = READ_TIMEOUT_MS
                sslSocket.startHandshake()
                socket = sslSocket
                reader = BufferedReader(InputStreamReader(sslSocket.getInputStream(), Charsets.UTF_8))
                writer = BufferedWriter(OutputStreamWriter(sslSocket.getOutputStream(), Charsets.UTF_8))
                sendCommand(writer, "EHLO sentinelle.local")
                expectCode(reader, listOf(250))
            }

            sendCommand(writer, "AUTH LOGIN")
            expectCode(reader, listOf(334))
            sendCommand(writer, Base64.encodeToString(username.trim().toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            expectCode(reader, listOf(334))
            sendCommand(writer, Base64.encodeToString(password.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            expectCode(reader, listOf(235))

            sendCommand(writer, "MAIL FROM:<${fromEmail.trim()}>")
            expectCode(reader, listOf(250))
            sendCommand(writer, "RCPT TO:<${toEmail.trim()}>")
            expectCode(reader, listOf(250, 251))
            sendCommand(writer, "DATA")
            expectCode(reader, listOf(354))

            val boundary = "Sentinelle_${UUID.randomUUID().toString().replace("-", "")}"
            val encodedSubject = "=?UTF-8?B?${Base64.encodeToString(subject.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)}?="

            writer.write("From: Sentinelle Antivol <${fromEmail.trim()}>\r\n")
            writer.write("To: <${toEmail.trim()}>\r\n")
            writer.write("Subject: $encodedSubject\r\n")
            writer.write("MIME-Version: 1.0\r\n")
            writer.write("Content-Type: multipart/mixed; boundary=\"$boundary\"\r\n")
            writer.write("\r\n")

            writer.write("--$boundary\r\n")
            writer.write("Content-Type: text/plain; charset=UTF-8\r\n")
            writer.write("Content-Transfer-Encoding: base64\r\n\r\n")
            writeWrappedBase64(writer, textBody.toByteArray(Charsets.UTF_8))

            attachments.forEach { (filename, mimeType, file) ->
                writer.write("--$boundary\r\n")
                writer.write("Content-Type: $mimeType; name=\"$filename\"\r\n")
                writer.write("Content-Disposition: attachment; filename=\"$filename\"\r\n")
                writer.write("Content-Transfer-Encoding: base64\r\n\r\n")
                val bytes = file.readBytes()
                writeWrappedBase64(writer, bytes)
            }

            writer.write("--$boundary--\r\n")
            writer.write(".\r\n")
            writer.flush()
            expectCode(reader, listOf(250))

            runCatching {
                sendCommand(writer, "QUIT")
            }
            EmailSendResult.Success
        } catch (e: Exception) {
            EmailSendResult.Failure(e.message?.take(180) ?: "Erreur réseau SMTP")
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun writeWrappedBase64(writer: BufferedWriter, data: ByteArray) {
        val encoded = Base64.encodeToString(data, Base64.NO_WRAP)
        var offset = 0
        while (offset < encoded.length) {
            val end = (offset + 76).coerceAtMost(encoded.length)
            writer.write(encoded.substring(offset, end))
            writer.write("\r\n")
            offset = end
        }
        writer.write("\r\n")
    }

    private fun sendCommand(writer: BufferedWriter, cmd: String) {
        writer.write(cmd)
        writer.write("\r\n")
        writer.flush()
    }

    private fun expectCode(reader: BufferedReader, expected: List<Int>) {
        var lastLine = ""
        while (true) {
            val line = reader.readLine()
                ?: throw IllegalStateException("Connexion SMTP interrompue par le serveur.")
            lastLine = line
            if (line.length >= 4 && line[3] == ' ') {
                break
            }
            if (line.length == 3) {
                break
            }
        }
        val code = lastLine.take(3).toIntOrNull()
        if (code == null || code !in expected) {
            throw IllegalStateException("Réponse SMTP inattendue : $lastLine")
        }
    }

    private fun formatDate(millis: Long): String =
        SimpleDateFormat("dd/MM/yyyy à HH:mm:ss", Locale.FRANCE).format(Date(millis))
}
