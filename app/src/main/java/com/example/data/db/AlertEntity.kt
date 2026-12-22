package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AlertEventType
import com.example.data.model.AlertStatus

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventType: String,
    val status: String,
    val timestampMillis: Long,
    val frontPhotoPath: String? = null,
    val extraFrontPhotoPath: String? = null,
    val rearPhotoPath: String? = null,
    val videoPath: String? = null,
    val videoThumbnailPath: String? = null,
    val videoDurationSeconds: Int = 0,
    val audioIncluded: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val locationTimestampMillis: Long? = null,
    val locationSource: String? = null,
    val mapsUrl: String? = null,
    val simCarrier: String? = null,
    val simCountryIso: String? = null,
    val simDetails: String? = null,
    val diagnosticNote: String? = null,
    val sendAttempts: Int = 0,
    val lastSendError: String? = null,
    val sentAtMillis: Long? = null,
    val uniqueKey: String = ""
) {
    val parsedEventType: AlertEventType
        get() = AlertEventType.fromCode(eventType)

    val parsedStatus: AlertStatus
        get() = AlertStatus.fromCode(status)

    val hasLocation: Boolean
        get() = latitude != null && longitude != null

    val hasAnyMedia: Boolean
        get() = !frontPhotoPath.isNullOrBlank() ||
            !extraFrontPhotoPath.isNullOrBlank() ||
            !rearPhotoPath.isNullOrBlank() ||
            !videoPath.isNullOrBlank()
}
