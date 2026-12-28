package de.mm20.launcher2.ui.camera

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.CaptureResult
import androidx.camera.camera2.interop.Camera2Interop
import android.net.Uri
import android.media.MediaFormat
import android.util.Rational
import android.view.Surface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.core.*
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

/** Lifecycle-bound native capture; never hands the camera off to another application. */
@androidx.annotation.OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class, ExperimentalZeroShutterLag::class)
internal class NativeCamera(private val context: Context, private val owner: LifecycleOwner) {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val main = ContextCompat.getMainExecutor(context)
    private var provider: ProcessCameraProvider? = null
    private var extensions: ExtensionsManager? = null
    private var viewfinder: PreviewView? = null
    private var photo: ImageCapture? = null
    private var video: VideoCapture<Recorder>? = null
    var camera: Camera? = null; private set
    var recording: Recording? = null; private set
    var isoRange: android.util.Range<Int>? = null; private set
    var exposureRange: android.util.Range<Long>? = null; private set
    var manualAvailable = false; private set
    var maxFocusDiopters = 0f; private set
    data class Lens(val id: String, val focalLengthMm: Float)
    var lenses = emptyList<Lens>(); private set
    var rawAvailable = false; private set
    var analysisAvailable = false; private set
    var macroAvailable = false; private set
    var awbModes: List<Int> = emptyList(); private set
    var aeLockAvailable = false; private set
    private var extensionActive = false
    @Volatile private var closed = false
    private val binding = CameraSessionToken()
    private var boundUseCases = emptyList<UseCase>()
    private var videoSession: Any? = null
    private var videoExport: CameraVideoExport? = null
    var faceAvailable = false; private set
    @Volatile var onFace: (() -> Unit)? = null
    @Volatile var onMotion: (() -> Unit)? = null
    @Volatile var onCode: ((CameraCode) -> Unit)? = null
    private val codeDecoder = CameraCodeDecoder()
    private var lastCodeScan = 0L
    private var lastCodeText: String? = null
    private var lastCodeAt = 0L
    private var lastAutomaticCapture = 0L
    private fun trigger(face: Boolean, token: Any) {
        if (!binding.accepts(token)) return
        val callback = if (face) onFace else onMotion
        val now = android.os.SystemClock.elapsedRealtime()
        if (callback != null && now - lastAutomaticCapture >= 5000) {
            lastAutomaticCapture = now
            main.execute { if (!closed && binding.accepts(token) && owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                (if (face) onFace else onMotion)?.invoke()
            } }
        }
    }

    fun bind(view: PreviewView, front: Boolean, mode: Int, highResolution: Boolean, videoOptions: CameraVideoOptions, landscape: Boolean, automaticPhoto: Boolean, lensId: String?,
        onVideoSupport: (CameraVideoSupport) -> Unit, onReady: (Set<Int>) -> Unit, onHistogram: (List<Float>) -> Unit, onError: (String) -> Unit) {
        unbind()
        viewfinder = view
        val token = binding.snapshot()
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (closed || !binding.accepts(token)) return@addListener
            try {
                val p = future.get(); provider = p
                val extensionFuture = ExtensionsManager.getInstanceAsync(context, p)
                extensionFuture.addListener({
                    if (closed || !binding.accepts(token)) return@addListener
                    try {
                        val ext = extensionFuture.get(); extensions = ext
                        val facing = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                        val candidates = facing.filter(p.availableCameraInfos)
                        lenses = candidates.mapNotNull { candidate ->
                            val info = Camera2CameraInfo.from(candidate)
                            info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                                ?.firstOrNull()?.let { Lens(info.cameraId, it) }
                        }.sortedBy { it.focalLengthMm }
                        val base = candidates.firstOrNull { Camera2CameraInfo.from(it).cameraId == lensId }?.cameraSelector ?: facing
                        val modes = setOf(ExtensionMode.BOKEH, ExtensionMode.NIGHT, ExtensionMode.HDR).filter { runCatching { ext.isExtensionAvailable(base, it) }.getOrDefault(false) }.toSet()
                        val selected = if (mode in modes) ext.getExtensionEnabledCameraSelector(base, mode) else base
                        val previewBuilder = Preview.Builder()
                        val cameraInfo = base.filter(p.availableCameraInfos).first()
                        val initialInfo = Camera2CameraInfo.from(cameraInfo)
                        val faceModes = initialInfo.getCameraCharacteristic(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_FACE_DETECT_MODES) ?: intArrayOf()
                        faceAvailable = mode == MODE_PHOTO && CaptureRequest.STATISTICS_FACE_DETECT_MODE_SIMPLE in faceModes
                        if (faceAvailable) Camera2Interop.Extender(previewBuilder)
                            .setCaptureRequestOption(CaptureRequest.STATISTICS_FACE_DETECT_MODE, CaptureRequest.STATISTICS_FACE_DETECT_MODE_SIMPLE)
                            .setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
                                override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
                                    if (binding.accepts(token) && !result.get(CaptureResult.STATISTICS_FACES).isNullOrEmpty()) trigger(true, token)
                                }
                            })
                        val preview = previewBuilder.build().also { it.setSurfaceProvider(view.surfaceProvider) }
                        val allowZsl = automaticPhoto && mode == MODE_PHOTO && !highResolution && cameraInfo.isZslSupported
                        fun buildPhoto(high: Boolean, zsl: Boolean = false): ImageCapture = ImageCapture.Builder().apply {
                            if (high) {
                                setResolutionSelector(ResolutionSelector.Builder()
                                    .setAllowedResolutionMode(ResolutionSelector.PREFER_HIGHER_RESOLUTION_OVER_CAPTURE_RATE)
                                    .build())
                            } else setTargetResolution(android.util.Size(2560, 1920))
                            setCaptureMode(when {
                                high || mode in modes -> ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                                zsl -> ImageCapture.CAPTURE_MODE_ZERO_SHUTTER_LAG
                                else -> ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                            })
                        }.build()
                        photo = if (mode == MODE_CODE) null else buildPhoto(highResolution, allowZsl)
                        if (mode == MODE_VIDEO) {
                            val avc = MediaFormat.MIMETYPE_VIDEO_AVC
                            val hevc = MediaFormat.MIMETYPE_VIDEO_HEVC
                            val hevcQualities = Recorder.getVideoCapabilities(cameraInfo, hevc)
                                ?.getSupportedQualities(DynamicRange.SDR).orEmpty()
                            val standard = videoOptions.mode == CameraVideoMode.Standard
                            val avcCapabilities = Recorder.getVideoCapabilities(cameraInfo, avc)
                            val avcQualities = avcCapabilities?.getSupportedQualities(DynamicRange.SDR).orEmpty()
                            val ranges = cameraInfo.supportedFrameRateRanges
                            val creativeRate = ranges.filter { it.upper in 1..30 }.maxOfOrNull { it.upper }
                            // CameraX only guarantees stabilization up to 1080p and 30 fps.
                            val stabilization = avcCapabilities?.isStabilizationSupported == true &&
                                creativeRate != null && avcQualities.any { it == Quality.HD || it == Quality.FHD || it == Quality.SD }
                            val portrait = (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager)
                                .deviceConfigurationInfo.reqGlEsVersion >= 0x30000
                            val useHevc = standard && videoOptions.hevc && hevcQualities.isNotEmpty()
                            val qualities = if (useHevc) hevcQualities else avcQualities
                            val fps = ranges.filter { it.upper == 30 || it.upper == 60 }
                            onVideoSupport(CameraVideoSupport(qualities.toSet(), fps.map { it.upper }.toSet(), hevcQualities.isNotEmpty(),
                                stabilization, portrait))
                            val requestedQuality = videoOptions.quality.quality
                            val recorder = Recorder.Builder().apply {
                                setQualitySelector(QualitySelector.from(requestedQuality, FallbackStrategy.lowerQualityOrHigherThan(requestedQuality)))
                                if (useHevc) setVideoMimeType(hevc)
                                else if (qualities.isNotEmpty()) setVideoMimeType(avc)
                            }.build()
                            video = VideoCapture.Builder(recorder).apply {
                                setTargetRotation(view.display?.rotation ?: Surface.ROTATION_0)
                                val target = if (standard) videoOptions.fps else creativeRate
                                val matching = ranges.filter { it.upper == target }
                                val range = if (videoOptions.mode == CameraVideoMode.Nightscape) {
                                    // A variable rate lets auto exposure use longer frames in dim scenes.
                                    matching.minByOrNull { it.lower }
                                } else matching.maxByOrNull { it.lower }
                                range?.let(::setTargetFrameRate)
                                if (stabilization && videoOptions.mode == CameraVideoMode.Hyperlapse) {
                                    setVideoStabilizationEnabled(true)
                                }
                            }.build()
                        }
                        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                        // INVARIANT: Code mode binds preview and analysis without reserving a still capture stream.
                        var lastHistogram = 0L
                        var previousLuminance: IntArray? = null
                        analysis.setAnalyzer(executor) { image ->
                            try {
                                val time = android.os.SystemClock.elapsedRealtime()
                                val scanInterval = if (mode == MODE_CODE) 250L else 700L
                                if (onCode != null && time - lastCodeScan >= scanInterval) {
                                    lastCodeScan = time
                                    val plane = image.planes[0]
                                    val result = codeDecoder.decode(plane.buffer, image.width, image.height, plane.rowStride, plane.pixelStride)
                                    if (result != null && (result.text != lastCodeText || time - lastCodeAt > 10_000)) {
                                        lastCodeText = result.text; lastCodeAt = time
                                        main.execute {
                                            if (!closed && binding.accepts(token) && owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) onCode?.invoke(result)
                                        }
                                    }
                                }
                                if (mode == MODE_PHOTO && time - lastHistogram > 350) {
                                    lastHistogram = time
                                    val plane = image.planes[0]; val buffer = plane.buffer; val bins = FloatArray(32)
                                    for (y in 0 until image.height step 8) for (x in 0 until image.width step 8) {
                                        val offset = y * plane.rowStride + x * plane.pixelStride
                                        if (offset < buffer.limit()) bins[(buffer.get(offset).toInt() and 255) / 8]++
                                    }
                                    val luminance = IntArray(32 * 24) { index ->
                                        val x = (index % 32) * (image.width - 1) / 31
                                        val y = (index / 32) * (image.height - 1) / 23
                                        buffer.get(y * plane.rowStride + x * plane.pixelStride).toInt() and 255
                                    }
                                    previousLuminance?.let { previous ->
                                        if (luminance.indices.sumOf { kotlin.math.abs(luminance[it] - previous[it]) }.toFloat() / luminance.size > 20f) trigger(false, token)
                                    }
                                    previousLuminance = luminance
                                    val maximum = bins.maxOrNull()?.coerceAtLeast(1f) ?: 1f
                                    main.execute { if (!closed && binding.accepts(token)) onHistogram(bins.map { it / maximum }) }
                                }
                            } finally { image.close() }
                        }
                        analysisAvailable = false
                        fun bindCases(selector: CameraSelector, vararg cases: UseCase): Camera {
                            return p.bindToLifecycle(owner, selector, *cases).also { boundUseCases = cases.toList() }
                        }
                        fun bindPhoto(): Camera =
                            if (mode in modes) bindCases(selected, preview, photo!!)
                            else try { bindCases(base, preview, photo!!, analysis).also { analysisAvailable = true } }
                            catch (failure: IllegalArgumentException) {
                                if (photo?.captureMode == ImageCapture.CAPTURE_MODE_ZERO_SHUTTER_LAG) throw failure
                                bindCases(base, preview, photo!!)
                            }
                        camera = if (mode == MODE_VIDEO && videoOptions.cinematic) {
                            val ratio = if (landscape) Rational(21, 9) else Rational(9, 21)
                            val viewport = ViewPort.Builder(ratio, view.display?.rotation ?: Surface.ROTATION_0).build()
                            val cases = listOf(preview, checkNotNull(video))
                            val group = UseCaseGroup.Builder().setViewPort(viewport).apply { cases.forEach { addUseCase(it) } }.build()
                            p.bindToLifecycle(owner, base, group).also { boundUseCases = cases }
                        } else if (mode == MODE_VIDEO) bindCases(base, preview, video!!)
                            else if (mode == MODE_CODE) bindCases(base, preview, analysis).also { analysisAvailable = true }
                            else try { bindPhoto() }
                            catch (failure: IllegalArgumentException) {
                                if (!highResolution && !allowZsl) throw failure
                                photo = buildPhoto(false)
                                bindPhoto()
                            }
                        val info = Camera2CameraInfo.from(camera!!.cameraInfo)
                        val capabilities = info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
                        rawAvailable = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW in capabilities
                        macroAvailable = mode == MODE_PHOTO && CaptureRequest.CONTROL_AF_MODE_MACRO in
                            (info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf())
                        extensionActive = mode in modes
                        awbModes = if (extensionActive) emptyList() else info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)?.toList().orEmpty()
                        aeLockAvailable = !extensionActive && info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE) == true
                        manualAvailable = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in capabilities && mode == MODE_PHOTO
                        maxFocusDiopters = if (manualAvailable && CaptureRequest.CONTROL_AF_MODE_OFF in
                            (info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf())) {
                            info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
                        } else 0f
                        isoRange = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
                        exposureRange = info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
                        onReady(modes)
                    } catch (error: Exception) { onError(error.message.orEmpty()) }
                }, main)
            } catch (error: Exception) { onError(error.message.orEmpty()) }
        }, main)
    }

    fun focus(view: PreviewView, x: Float, y: Float) {
        val point = view.meteringPointFactory.createPoint(x, y)
        camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).setAutoCancelDuration(5, java.util.concurrent.TimeUnit.SECONDS).build())
    }
    fun zoom(ratio: Float) {
        val state = camera?.cameraInfo?.zoomState?.value ?: return
        camera?.cameraControl?.setZoomRatio(ratio.coerceIn(state.minZoomRatio, state.maxZoomRatio))
    }
    fun exposure(index: Int) { camera?.cameraControl?.setExposureCompensationIndex(index) }
    suspend fun bracketFrames(): List<File> {
        val bound = checkNotNull(camera)
        val imageCapture = checkNotNull(photo)
        val token = binding.snapshot()
        val state = bound.cameraInfo.exposureState
        val middle = state.exposureCompensationIndex
        val step = (1f / state.exposureCompensationStep.toFloat()).roundToInt().coerceAtLeast(1)
        val files = mutableListOf<File>()
        suspend fun compensate(index: Int) {
            check(binding.accepts(token))
            val future = bound.cameraControl.setExposureCompensationIndex(index)
            withContext(Dispatchers.IO) { future.get(5, java.util.concurrent.TimeUnit.SECONDS) }
        }
        try {
            for (offset in listOf(-step, step)) {
                val index = state.exposureCompensationRange.clamp(middle + offset)
                check(index != middle)
                compensate(index)
                check(binding.accepts(token))
                val file = withContext(Dispatchers.IO) {
                    File.createTempFile("telos-bracket", ".jpg", context.cacheDir).also(files::add)
                }
                withTimeout(10_000) {
                    suspendCancellableCoroutine<Unit> { continuation ->
                        imageCapture.flashMode = ImageCapture.FLASH_MODE_OFF
                        imageCapture.targetRotation = viewfinder?.display?.rotation ?: Surface.ROTATION_0
                        imageCapture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), photoSaver,
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                    if (continuation.isActive) continuation.resume(Unit) else file.delete()
                                }
                                override fun onError(error: ImageCaptureException) {
                                    file.delete()
                                    if (continuation.isActive) continuation.resumeWithException(error)
                                }
                            })
                    }
                }
            }
            compensate(middle)
            check(binding.accepts(token))
            return files
        } catch (failure: Throwable) {
            if (binding.accepts(token)) runCatching { bound.cameraControl.setExposureCompensationIndex(middle) }
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { files.forEach { it.delete() } }
            throw failure
        }
    }
    fun manual(enabled: Boolean, iso: Int, durationMs: Float, aeLock: Boolean, whiteBalance: Int, macro: Boolean, focusDiopters: Float?) {
        val control = camera?.let { Camera2CameraControl.from(it.cameraControl) } ?: return
        if (extensionActive) return
        val options = CaptureRequestOptions.Builder()
        if (enabled && focusDiopters != null && maxFocusDiopters > 0f) {
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            options.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, focusDiopters.coerceIn(0f, maxFocusDiopters))
        } else if (macro && macroAvailable) {
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_MACRO)
        }
        if (aeLockAvailable) options.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, aeLock)
        if (whiteBalance in awbModes) options.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, whiteBalance)
        if (enabled && manualAvailable) {
            val sensitivity = isoRange?.clamp(iso) ?: return
            val duration = exposureRange?.clamp((durationMs * 1_000_000).toLong()) ?: return
            options.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                .setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, sensitivity)
                .setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, duration)
        }
        control.setCaptureRequestOptions(options.build())
    }
    fun capture(format: String, keepExif: Boolean, flash: Boolean, hidden: Boolean, location: android.location.Location?, options: CameraPhotoOptions, onDone: (Uri?) -> Unit, onError: (String) -> Unit) {
        val capture = photo ?: run { onError("Camera not ready"); return }
        capture.targetRotation = viewfinder?.display?.rotation ?: android.view.Surface.ROTATION_0
        capture.flashMode = if (flash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        val temporary = try {
            File.createTempFile("capture", ".jpg", context.cacheDir)
        } catch (error: Exception) {
            onError(error.message.orEmpty())
            return
        }
        val metadata = ImageCapture.Metadata().apply { this.location = location }
        try {
            capture.takePicture(ImageCapture.OutputFileOptions.Builder(temporary).setMetadata(metadata).build(), photoSaver, object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    try {
                        val mime = when (format) { "PNG" -> "image/png"; "WebP" -> "image/webp"; else -> "image/jpeg" }
                        val extension = when (format) { "PNG" -> "png"; "WebP" -> "webp"; else -> "jpg" }
                        val values = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, "Telos_${System.currentTimeMillis()}.$extension")
                            put(MediaStore.Images.Media.MIME_TYPE, mime)
                            if (Build.VERSION.SDK_INT >= 29) { put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Telos"); put(MediaStore.Images.Media.IS_PENDING, 1) }
                        }
                        val hiddenFile = if (hidden) File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "TelosHidden").let { directory ->
                            check(directory.exists() || directory.mkdirs())
                            File(directory, ".nomedia").createNewFile()
                            File(directory, values.getAsString(MediaStore.Images.Media.DISPLAY_NAME))
                        } else null
                        val uri = if (hiddenFile != null) Uri.fromFile(hiddenFile) else context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("Media storage unavailable")
                        try {
                            val passthrough = format == "JPEG" && keepExif &&
                                options.aspect == null && options.watermark == null && options.filter == 0 &&
                                options.effect == CameraPhotoEffect.None && options.lut == null && options.brackets.isEmpty()
                            val encoded = if (passthrough) temporary else File.createTempFile("camera-export", ".tmp", context.cacheDir)
                            try {
                                if (!passthrough) encodeCameraPhoto(temporary, encoded, format, keepExif, location, options)
                                (hiddenFile?.outputStream() ?: context.contentResolver.openOutputStream(uri))?.use { destination ->
                                    encoded.inputStream().use { it.copyTo(destination) }
                                } ?: error("Media storage unavailable")
                            } finally { if (encoded !== temporary) encoded.delete() }
                            if (hiddenFile == null && Build.VERSION.SDK_INT >= 29) {
                                check(context.contentResolver.update(uri, ContentValues().apply {
                                    put(MediaStore.Images.Media.IS_PENDING, 0)
                                }, null, null) == 1) { "Could not publish photo" }
                            }
                            main.execute { onDone(uri) }
                        } catch (error: Exception) { if (hiddenFile != null) hiddenFile.delete() else context.contentResolver.delete(uri, null, null); throw error }
                    } catch (error: Exception) { main.execute { onError(error.message.orEmpty()) } }
                    finally { temporary.delete() }
                }
                override fun onError(error: ImageCaptureException) { temporary.delete(); main.execute { onError(error.message.orEmpty()) } }
            })
        } catch (error: Exception) {
            temporary.delete()
            onError(error.message.orEmpty())
        }
    }
    fun captureDocument(destination: File, onDone: () -> Unit, onError: (String) -> Unit) {
        val capture = photo ?: run { onError("Camera not ready"); return }
        capture.targetRotation = viewfinder?.display?.rotation ?: android.view.Surface.ROTATION_0
        try {
            capture.takePicture(ImageCapture.OutputFileOptions.Builder(destination).build(), main,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) { main.execute(onDone) }
                    override fun onError(error: ImageCaptureException) { main.execute { onError(error.message.orEmpty()) } }
                })
        } catch (error: Exception) { onError(error.message.orEmpty()) }
    }

    @Suppress("MissingPermission")
    fun startVideo(options: CameraVideoOptions, audio: Boolean, flash: Boolean, onStarted: () -> Unit,
        onProcessing: () -> Unit, onDone: (Uri?) -> Unit, onError: (String) -> Unit) {
        val capture = video ?: run { onError("Camera not ready"); return }
        if (recording != null || videoExport != null) return
        val boundToken = binding.snapshot()
        val recordingToken = Any()
        val control = camera?.cameraControl
        var staging: File? = null
        try {
            capture.targetRotation = viewfinder?.display?.rotation ?: android.view.Surface.ROTATION_0
            control?.enableTorch(flash)
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "Telos_${System.currentTimeMillis()}.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Telos")
            }
            val standard = options.mode == CameraVideoMode.Standard
            val source = if (standard) null else File(context.cacheDir, "telos-video-capture-${UUID.randomUUID()}.mp4")
            staging = source
            var pending = if (source != null) {
                val fileOptions = FileOutputOptions.Builder(source).setFileSizeLimit(512L * 1024 * 1024)
                if (!options.mode.silent) fileOptions.setDurationLimitMillis(60_000)
                capture.output.prepareRecording(context, fileOptions.build())
            } else capture.output.prepareRecording(context, MediaStoreOutputOptions.Builder(
                context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            ).setContentValues(values).build())
            if (audio) pending = pending.withAudioEnabled()
            videoSession = recordingToken
            recording = pending.start(main) { event ->
                if (videoSession === recordingToken) {
                    when (event) {
                        is VideoRecordEvent.Start -> if (!closed && binding.accepts(boundToken)) onStarted() else Unit
                        is VideoRecordEvent.Finalize -> {
                            recording = null
                            videoSession = null
                            if (!closed && binding.accepts(boundToken)) {
                                control?.enableTorch(false)
                                val reachedLimit = source != null && event.recordingStats.numBytesRecorded > 0 &&
                                    (event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED ||
                                        event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED)
                                if (event.hasError() && !reachedLimit) {
                                    CameraVideoExport.deleteStaging(source)
                                    onError(event.cause?.message ?: event.error.toString())
                                } else if (source == null) {
                                    onDone(event.outputResults.outputUri)
                                } else {
                                    onProcessing()
                                    videoExport = CameraVideoExport(
                                        context, source, values, options,
                                        options.mode.speedForClip(event.recordingStats.recordedDurationNanos, options.timelapseSpeed),
                                        onDone = {
                                            if (binding.accepts(boundToken)) { videoExport = null; onDone(it) }
                                        },
                                        onError = {
                                            if (binding.accepts(boundToken)) { videoExport = null; onError(it) }
                                        },
                                    )
                                    videoExport?.start()
                                }
                            } else CameraVideoExport.deleteStaging(source)
                        }
                    }
                } else if (event is VideoRecordEvent.Finalize) CameraVideoExport.deleteStaging(source)
            }
        } catch (error: Exception) {
            CameraVideoExport.deleteStaging(staging)
            videoSession = null
            recording = null
            runCatching { control?.enableTorch(false) }
            onError(error.message.orEmpty())
        }
    }
    val cameraId: String? get() = camera?.let { Camera2CameraInfo.from(it.cameraInfo).cameraId }
    fun unbind() {
        binding.invalidate()
        runCatching { videoExport?.cancel() }
        videoExport = null
        if (recording != null) runCatching { camera?.cameraControl?.enableTorch(false) }
        recording?.stop()
        recording = null
        videoSession = null
        if (boundUseCases.isNotEmpty()) provider?.unbind(*boundUseCases.toTypedArray())
        boundUseCases = emptyList()
        camera = null
        photo = null
        video = null
        macroAvailable = false
        rawAvailable = false
        manualAvailable = false
        maxFocusDiopters = 0f
        analysisAvailable = false
        faceAvailable = false
        aeLockAvailable = false
        awbModes = emptyList()
        isoRange = null
        exposureRange = null
        extensionActive = false
    }

    fun close() {
        closed = true
        onFace = null
        onMotion = null
        onCode = null
        unbind()
        viewfinder = null
        executor.shutdown()
    }

    companion object {
        // Accepted photo saves own their temporary files even after the preview closes.
        private val photoSaver = Executors.newSingleThreadExecutor()
        const val MODE_PHOTO = 0
        const val MODE_VIDEO = -1
        const val MODE_CODE = -2
    }
}
