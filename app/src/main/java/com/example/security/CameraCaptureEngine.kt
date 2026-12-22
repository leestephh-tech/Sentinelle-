package com.example.security

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.media.MediaMetadataRetriever
import android.view.Display
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.data.model.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

data class CaptureBundleResult(
    val frontPhotoPath: String? = null,
    val extraFrontPhotoPath: String? = null,
    val rearPhotoPath: String? = null,
    val videoPath: String? = null,
    val videoThumbnailPath: String? = null,
    val recordedDurationSeconds: Int = 0,
    val audioIncluded: Boolean = false,
    val diagnostics: List<String> = emptyList()
)

private class CaptureLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry

    fun start() {
        registry.currentState = Lifecycle.State.CREATED
        registry.currentState = Lifecycle.State.STARTED
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}

/**
 * Real CameraX capture engine for front photo burst, rear environment photo,
 * and 20s front video + optional audio recording with JPEG thumbnail generation.
 */
object CameraCaptureEngine {

    suspend fun captureEvidence(
        context: Context,
        outputDir: File,
        settings: AppSettings,
        capturePrefix: String,
        onStatus: (String) -> Unit = {}
    ): CaptureBundleResult {
        val diagnostics = mutableListOf<String>()
        if (!PermissionHelper.hasCamera(context)) {
            diagnostics.add("Caméra : autorisation non accordée.")
            return CaptureBundleResult(diagnostics = diagnostics)
        }
        if (!outputDir.exists()) outputDir.mkdirs()

        val cameraProvider = obtainCameraProvider(context)
        if (cameraProvider == null) {
            diagnostics.add("Caméra : impossible d'initialiser CameraX (ressource occupée ou restreinte par Android 15).")
            return CaptureBundleResult(diagnostics = diagnostics)
        }

        var frontPhoto: String? = null
        var extraFrontPhoto: String? = null
        var rearPhoto: String? = null
        var videoPath: String? = null
        var videoThumb: String? = null
        var recordedSeconds = 0
        var audioIncluded = false

        val displayRotation = context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

        // 1. Front photo burst
        if (settings.frontCameraEnabled) {
            onStatus("Capture photo frontale…")
            val hasFront = runCatching {
                cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
            }.getOrDefault(false)
            if (hasFront) {
                val file1 = File(outputDir, "${capturePrefix}_front_1.jpg")
                val file2 = if (settings.frontBurstCount >= 2) {
                    File(outputDir, "${capturePrefix}_front_2.jpg")
                } else null
                val captured = capturePhotosWithLifecycle(
                    context = context,
                    provider = cameraProvider,
                    selector = CameraSelector.DEFAULT_FRONT_CAMERA,
                    targetRotation = displayRotation,
                    outputFiles = listOfNotNull(file1, file2)
                )
                frontPhoto = captured.getOrNull(0)
                extraFrontPhoto = captured.getOrNull(1)
                if (frontPhoto == null) {
                    diagnostics.add("Caméra avant : prise de vue impossible (accès bloqué en arrière-plan ou capteur occupé).")
                }
            } else {
                diagnostics.add("Caméra avant absente sur cet appareil.")
            }
        }

        // 2. Front video + optional audio (20s by default)
        if (settings.videoEnabled) {
            val hasFront = runCatching {
                cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
            }.getOrDefault(false)
            if (hasFront) {
                val duration = settings.videoDurationSeconds.coerceIn(5, 30)
                val useAudio = settings.audioEnabled && PermissionHelper.hasAudio(context)
                if (settings.audioEnabled && !PermissionHelper.hasAudio(context)) {
                    diagnostics.add("Audio : autorisation microphone absente, vidéo enregistrée sans son.")
                }
                onStatus("Enregistrement vidéo (${duration}s)…")
                val outVideo = File(outputDir, "${capturePrefix}_front_video.mp4")
                val videoOk = recordFrontVideo(
                    context = context,
                    provider = cameraProvider,
                    selector = CameraSelector.DEFAULT_FRONT_CAMERA,
                    targetRotation = displayRotation,
                    outputFile = outVideo,
                    durationSeconds = duration,
                    withAudio = useAudio
                )
                if (videoOk && outVideo.exists() && outVideo.length() > 0L) {
                    videoPath = outVideo.absolutePath
                    recordedSeconds = duration
                    audioIncluded = useAudio
                    val thumbFile = File(outputDir, "${capturePrefix}_thumb.jpg")
                    if (generateThumbnail(outVideo, thumbFile)) {
                        videoThumb = thumbFile.absolutePath
                    }
                } else {
                    runCatching { outVideo.delete() }
                    diagnostics.add("Vidéo : enregistrement interrompu ou bloqué par les restrictions Android 15.")
                }
            } else {
                diagnostics.add("Vidéo frontale impossible : caméra avant absente.")
            }
        }

        // 3. Rear photo (surroundings)
        if (settings.rearCameraEnabled) {
            onStatus("Capture photo arrière…")
            val hasRear = runCatching {
                cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
            }.getOrDefault(false)
            if (hasRear) {
                val rearFile = File(outputDir, "${capturePrefix}_rear.jpg")
                val captured = capturePhotosWithLifecycle(
                    context = context,
                    provider = cameraProvider,
                    selector = CameraSelector.DEFAULT_BACK_CAMERA,
                    targetRotation = displayRotation,
                    outputFiles = listOf(rearFile)
                )
                rearPhoto = captured.firstOrNull()
                if (rearPhoto == null) {
                    diagnostics.add("Caméra arrière : prise de vue impossible (arrière-plan ou capteur occupé).")
                }
            } else {
                diagnostics.add("Caméra arrière absente sur cet appareil.")
            }
        }

        withContext(Dispatchers.Main) {
            runCatching { cameraProvider.unbindAll() }
        }

        return CaptureBundleResult(
            frontPhotoPath = frontPhoto,
            extraFrontPhotoPath = extraFrontPhoto,
            rearPhotoPath = rearPhoto,
            videoPath = videoPath,
            videoThumbnailPath = videoThumb,
            recordedDurationSeconds = recordedSeconds,
            audioIncluded = audioIncluded,
            diagnostics = diagnostics
        )
    }

    private suspend fun obtainCameraProvider(context: Context): ProcessCameraProvider? =
        withTimeoutOrNull(8_000L) {
            suspendCancellableCoroutine { cont ->
                val future = ProcessCameraProvider.getInstance(context)
                future.addListener(
                    {
                        val provider = runCatching { future.get() }.getOrNull()
                        if (cont.isActive) cont.resume(provider)
                    },
                    ContextCompat.getMainExecutor(context)
                )
            }
        }

    private suspend fun capturePhotosWithLifecycle(
        context: Context,
        provider: ProcessCameraProvider,
        selector: CameraSelector,
        targetRotation: Int,
        outputFiles: List<File>
    ): List<String> {
        val lifecycleOwner = CaptureLifecycleOwner()
        val imageCapture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setTargetRotation(targetRotation)
            .build()

        val bound = withContext(Dispatchers.Main) {
            runCatching {
                provider.unbindAll()
                lifecycleOwner.start()
                provider.bindToLifecycle(lifecycleOwner, selector, imageCapture)
                true
            }.getOrDefault(false)
        }
        if (!bound) {
            withContext(Dispatchers.Main) { lifecycleOwner.stop() }
            return emptyList()
        }

        // Short warm-up for auto-exposure stabilization
        delay(650L)

        val savedPaths = mutableListOf<String>()
        try {
            outputFiles.forEachIndexed { idx, file ->
                val ok = withTimeoutOrNull(10_000L) {
                    suspendCancellableCoroutine { cont ->
                        val options = ImageCapture.OutputFileOptions.Builder(file).build()
                        imageCapture.takePicture(
                            options,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    if (cont.isActive) cont.resume(true)
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    if (cont.isActive) cont.resume(false)
                                }
                            }
                        )
                    }
                } ?: false

                if (ok && file.exists() && file.length() > 0L) {
                    savedPaths.add(file.absolutePath)
                } else {
                    runCatching { file.delete() }
                }
                if (idx < outputFiles.lastIndex) {
                    delay(450L)
                }
            }
        } finally {
            withContext(Dispatchers.Main) {
                runCatching { provider.unbindAll() }
                lifecycleOwner.stop()
            }
        }
        return savedPaths
    }

    @SuppressLint("MissingPermission")
    private suspend fun recordFrontVideo(
        context: Context,
        provider: ProcessCameraProvider,
        selector: CameraSelector,
        targetRotation: Int,
        outputFile: File,
        durationSeconds: Int,
        withAudio: Boolean
    ): Boolean {
        val lifecycleOwner = CaptureLifecycleOwner()
        val qualitySelector = QualitySelector.fromOrderedList(
            listOf(Quality.HD, Quality.SD, Quality.LOWEST),
            FallbackStrategy.lowerQualityOrHigherThan(Quality.LOWEST)
        )
        val recorder = Recorder.Builder()
            .setQualitySelector(qualitySelector)
            .build()
        val videoCapture = VideoCapture.Builder(recorder)
            .setTargetRotation(targetRotation)
            .build()

        val bound = withContext(Dispatchers.Main) {
            runCatching {
                provider.unbindAll()
                lifecycleOwner.start()
                provider.bindToLifecycle(lifecycleOwner, selector, videoCapture)
                true
            }.getOrDefault(false)
        }
        if (!bound) {
            withContext(Dispatchers.Main) { lifecycleOwner.stop() }
            return false
        }

        delay(450L)

        var activeRecording: Recording? = null
        val success = try {
            withTimeoutOrNull((durationSeconds + 12) * 1000L) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    val outputOptions = FileOutputOptions.Builder(outputFile).build()
                    var pending = videoCapture.output.prepareRecording(context, outputOptions)
                    if (withAudio) {
                        pending = pending.withAudioEnabled()
                    }
                    activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                        if (event is VideoRecordEvent.Finalize) {
                            if (cont.isActive) {
                                cont.resume(!event.hasError())
                            }
                        }
                    }

                    // Schedule timed stop on main executor
                    val handler = android.os.Handler(android.os.Looper.getMainLooper())
                    val stopRunnable = Runnable {
                        runCatching { activeRecording?.stop() }
                    }
                    handler.postDelayed(stopRunnable, durationSeconds * 1000L)
                    cont.invokeOnCancellation {
                        handler.removeCallbacks(stopRunnable)
                        runCatching { activeRecording?.stop() }
                    }
                }
            } ?: false
        } finally {
            runCatching { activeRecording?.stop() }
            withContext(Dispatchers.Main) {
                runCatching { provider.unbindAll() }
                lifecycleOwner.stop()
            }
        }
        return success
    }

    private suspend fun generateThumbnail(videoFile: File, targetFile: File): Boolean =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(videoFile.absolutePath)
                val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                    ?: return@withContext false
                FileOutputStream(targetFile).use { out ->
                    frame.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                frame.recycle()
                true
            } catch (_: Exception) {
                false
            } finally {
                runCatching { retriever.release() }
            }
        }
}
