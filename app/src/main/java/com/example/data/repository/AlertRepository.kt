package com.example.data.repository

import android.content.Context
import com.example.data.db.AlertDao
import com.example.data.db.AlertEntity
import com.example.data.model.AlertStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class AlertRepository(
    context: Context,
    private val alertDao: AlertDao
) {
    private val evidenceDir: File = File(context.applicationContext.filesDir, "evidence").apply {
        if (!exists()) mkdirs()
    }

    val allAlerts: Flow<List<AlertEntity>> = alertDao.observeAll()
    val alertCount: Flow<Int> = alertDao.observeCount()
    val pendingCount: Flow<Int> = alertDao.observePendingCount()

    fun observeById(id: Long): Flow<AlertEntity?> = alertDao.observeById(id)

    suspend fun getById(id: Long): AlertEntity? = alertDao.getById(id)

    suspend fun getByUniqueKey(key: String): AlertEntity? = alertDao.getByUniqueKey(key)

    suspend fun getPendingForSend(): List<AlertEntity> = alertDao.getPendingForSend()

    suspend fun getPendingDelayAlerts(): List<AlertEntity> = alertDao.getPendingDelayAlerts()

    suspend fun insertAndPrune(alert: AlertEntity, maxAlerts: Int): Long = withContext(Dispatchers.IO) {
        val insertedId = alertDao.insert(alert)
        pruneOldAlerts(maxAlerts)
        insertedId
    }

    suspend fun update(alert: AlertEntity) = withContext(Dispatchers.IO) {
        alertDao.update(alert)
    }

    suspend fun deleteAlert(alert: AlertEntity) = withContext(Dispatchers.IO) {
        deleteEvidenceFiles(alert)
        alertDao.deleteById(alert.id)
    }

    suspend fun deleteAlertById(id: Long) = withContext(Dispatchers.IO) {
        val existing = alertDao.getById(id)
        if (existing != null) {
            deleteEvidenceFiles(existing)
        }
        alertDao.deleteById(id)
    }

    suspend fun deleteAllAlertsAndFiles() = withContext(Dispatchers.IO) {
        val all = alertDao.getAllSnapshot()
        all.forEach { deleteEvidenceFiles(it) }
        alertDao.deleteAll()
        evidenceDir.listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    suspend fun markDelayCancelled(keepEvidence: Boolean): Int = withContext(Dispatchers.IO) {
        val delayed = alertDao.getPendingDelayAlerts()
        delayed.forEach { alert ->
            if (keepEvidence) {
                alertDao.update(
                    alert.copy(
                        status = AlertStatus.CANCELLED_OWNER.code,
                        diagnosticNote = buildString {
                            if (!alert.diagnosticNote.isNullOrBlank()) {
                                append(alert.diagnosticNote)
                                append("\n")
                            }
                            append("Envoi annulé : déverrouillage légitime détecté dans le délai de grâce.")
                        }
                    )
                )
            } else {
                deleteEvidenceFiles(alert)
                alertDao.deleteById(alert.id)
            }
        }
        delayed.size
    }

    suspend fun pruneOldAlerts(maxAlerts: Int) = withContext(Dispatchers.IO) {
        val safeMax = maxAlerts.coerceIn(10, 100)
        val all = alertDao.getAllSnapshot()
        if (all.size > safeMax) {
            all.drop(safeMax).forEach { old ->
                deleteEvidenceFiles(old)
                alertDao.deleteById(old.id)
            }
        }
    }

    fun evidenceStorageBytes(): Long {
        if (!evidenceDir.exists()) return 0L
        return evidenceDir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    fun evidenceDirectory(): File {
        if (!evidenceDir.exists()) evidenceDir.mkdirs()
        return evidenceDir
    }

    private fun deleteEvidenceFiles(alert: AlertEntity) {
        listOf(
            alert.frontPhotoPath,
            alert.extraFrontPhotoPath,
            alert.rearPhotoPath,
            alert.videoPath,
            alert.videoThumbnailPath
        ).forEach { path ->
            if (!path.isNullOrBlank()) {
                runCatching {
                    val file = File(path)
                    if (file.exists() && file.canonicalPath.startsWith(evidenceDir.canonicalPath)) {
                        file.delete()
                    }
                }
            }
        }
    }
}
