package de.mm20.launcher2.ui.camera

import de.mm20.launcher2.ui.component.dialogs.TelosDropdownMenu
import de.mm20.launcher2.ui.component.dialogs.TelosBottomSheet
import de.mm20.launcher2.ui.component.TelosCyberHeading
import de.mm20.launcher2.ui.component.AppPermissionSettingsButton
import de.mm20.launcher2.ui.component.openPermissionSettings
import de.mm20.launcher2.i18n.R as I18nR
import de.mm20.launcher2.base.R as BaseR

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.extensions.ExtensionMode
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected as selectedSemantics
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import de.mm20.launcher2.ui.component.virtualAppPopup
import de.mm20.launcher2.ui.component.TelosCyberAppBarTitle
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.koinInject
import androidx.navigation3.runtime.NavKey
import de.mm20.launcher2.ui.locals.LocalBackStack
import de.mm20.launcher2.ui.media.photos.photoFilterLabels
import de.mm20.launcher2.ui.media.photos.photoFilterMatrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object CameraRoute : NavKey

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(onFoodBarcode: ((String) -> Unit)? = null) {
    val scanner: DocumentScannerViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val scanPages by scanner.pages.collectAsState()
    val scanBusy by scanner.busy.collectAsState()
    var scanMode by remember { mutableStateOf(false) }
    var reviewScan by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val commsSettings: de.mm20.launcher2.preferences.comms.CommsSettings = koinInject()
    val disabledApps by remember(commsSettings) { commsSettings.disabledVirtualApps }.collectAsStateWithLifecycle(initialValue = null)
    val owner = LocalLifecycleOwner.current
    val backStack = LocalBackStack.current
    val scope = rememberCoroutineScope()
    val preferences = remember { context.getSharedPreferences("native_camera", 0) }
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var front by remember { mutableStateOf(false) }
    var lensId by remember(front) { mutableStateOf<String?>(null) }
    val foodScanner = onFoodBarcode != null
    var mode by rememberSaveable(foodScanner) {
        mutableIntStateOf(if (foodScanner) NativeCamera.MODE_CODE else NativeCamera.MODE_PHOTO)
    }
    val codeMode = mode == NativeCamera.MODE_CODE
    var scanTorch by remember { mutableStateOf(false) }
    LaunchedEffect(codeMode) { if (!codeMode) scanTorch = false }
    var ready by remember { mutableStateOf(false) }
    var resumed by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    val captures = remember(owner, front, mode, lensId) { CameraSessionToken() }
    var supported by remember { mutableStateOf(emptySet<Int>()) }
    var settings by remember { mutableStateOf(false) }
    var colorLut by remember { mutableStateOf<CameraColorLut?>(null) }
    var burstHdr by remember(front, lensId, mode) { mutableStateOf(false) }
    var grid by remember { mutableStateOf(preferences.getBoolean("grid", false)) }
    var histogram by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf(false) }
    var discreet by remember { mutableStateOf(false) }
    var videoOptions by remember { mutableStateOf(CameraVideoOptions(
        CameraVideoQuality.fromPreference(preferences.getString("video_quality", null)),
        preferences.getInt("video_fps", 0),
        preferences.getBoolean("video_cinematic", false),
        preferences.getBoolean("video_hevc", false),
    )) }
    var videoMode by rememberSaveable { mutableStateOf(CameraVideoMode.Standard) }
    var timeSpeed by rememberSaveable { mutableIntStateOf(10) }
    var creativeVideoQuality by rememberSaveable { mutableStateOf(CameraVideoQuality.FHD) }
    val currentVideoOptions = videoOptions.copy(
        mode = videoMode,
        quality = if (videoMode == CameraVideoMode.Standard) videoOptions.quality else creativeVideoQuality,
        timelapseSpeed = timeSpeed,
    )
    var videoSupport by remember { mutableStateOf(CameraVideoSupport()) }
    val windowSize = LocalWindowInfo.current.containerSize
    val landscapeVideo = windowSize.width > windowSize.height
    var framing by remember { mutableStateOf(CameraPhotoFraming.fromPreference(preferences.getString("photo_framing", null))) }
    fun setFraming(value: CameraPhotoFraming) {
        framing = value
        preferences.edit().putString("photo_framing", value.name).apply()
    }
    var macro by rememberSaveable { mutableStateOf(false) }
    var photoEffect by rememberSaveable { mutableStateOf(CameraPhotoEffect.None) }
    var tiltFocusY by rememberSaveable { mutableFloatStateOf(.5f) }
    var photoFilter by remember { mutableIntStateOf(preferences.getInt("photo_filter", 0).coerceIn(photoFilterLabels.indices)) }
    var highResolution by remember { mutableStateOf(preferences.getBoolean("photo_high_resolution", false)) }
    var watermarkEnabled by remember { mutableStateOf(preferences.getBoolean("photo_watermark", false)) }
    var watermark by remember { mutableStateOf(preferences.getString("photo_watermark_text", DEFAULT_CAMERA_WATERMARK) ?: DEFAULT_CAMERA_WATERMARK) }
    var keepExif by remember { mutableStateOf(preferences.getBoolean("exif", true)) }
    var audio by remember { mutableStateOf(true) }
    var format by remember { mutableStateOf(preferences.getString("format", "JPEG") ?: "JPEG") }
    var timer by remember { mutableIntStateOf(0) }
    var countdown by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var exportingVideo by remember { mutableStateOf(false) }
    var bins by remember { mutableStateOf(emptyList<Float>()) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var aeLock by remember { mutableStateOf(false) }
    var whiteBalance by remember { mutableIntStateOf(android.hardware.camera2.CaptureRequest.CONTROL_AWB_MODE_AUTO) }
    var manual by remember(front, mode, lensId) { mutableStateOf(false) }
    var focusDiopters by remember(front, mode, lensId, manual) { mutableStateOf<Float?>(null) }
    var iso by remember { mutableFloatStateOf(100f) }
    var shutter by remember { mutableFloatStateOf(10f) }
    var exposure by remember { mutableFloatStateOf(0f) }
    var rebind by remember { mutableIntStateOf(0) }
    var faceTrigger by remember { mutableStateOf(false) }
    var motionTrigger by remember { mutableStateOf(false) }
    var geotag by remember { mutableStateOf(false) }
    var hidden by remember { mutableStateOf(false) }
    var raw by remember { mutableStateOf(false) }
    var panorama by remember { mutableStateOf(false) }
    val slices = remember { mutableStateListOf<android.net.Uri>() }
    var captureJob by remember { mutableStateOf<Job?>(null) }
    var webcamUrl by remember { mutableStateOf<String?>(null) }
    var webcamStarting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val videoRecovery = remember(context.applicationContext) { CameraVideoRecoveryStore.forContext(context) }
    var recoveryCount by remember { mutableIntStateOf(0) }
    var showVideoRecovery by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(resumed, videoRecovery) {
        if (resumed) recoveryCount = withContext(Dispatchers.IO) { videoRecovery.entries().size }
    }
    var lastPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    var detectedCode by remember { mutableStateOf<CameraCode?>(null) }
    val preview = remember { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        scaleType = PreviewView.ScaleType.FILL_CENTER
    } }
    val camera = remember(owner) { NativeCamera(context, owner) }
    var webcam by remember { mutableStateOf<CameraWebcam?>(null) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    fun requestPermission() {
        permissions.launch(buildList { add(Manifest.permission.CAMERA); if (!codeMode && Build.VERSION.SDK_INT <= 28) add(Manifest.permission.WRITE_EXTERNAL_STORAGE) }.toTypedArray())
    }
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> audio = granted }
    fun error(value: String) { busy = false; recording = false; exportingVideo = false; message = context.getString(I18nR.string.camera_native_failed, value) }
    val importLut = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                colorLut = withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openInputStream(uri)).use { CameraColorLut.read(it) }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { message = context.getString(I18nR.string.camera_native_failed, ".cube") }
        }
    }
    fun saved() { busy = false; recording = false; exportingVideo = false; Toast.makeText(context, I18nR.string.camera_native_saved, Toast.LENGTH_SHORT).show() }
    fun canFinish(token: Any) =
        captures.accepts(token) && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    DisposableEffect(camera, captures) {
        onDispose { captures.invalidate() }
    }
    DisposableEffect(camera) {
        onDispose { webcam?.close(); webcam = null; camera.close() }
    }
    val currentCaptures by rememberUpdatedState(captures)
    DisposableEffect(owner, camera) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    permission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    resumed = true
                }
                Lifecycle.Event.ON_PAUSE -> {
                    resumed = false
                    detectedCode = null
                    scanTorch = false
                    currentCaptures.invalidate()
                    ready = false
                    captureJob?.cancel()
                    countdown = 0
                    webcam?.close()
                    webcam = null
                    webcamUrl = null
                    camera.unbind()
                    recording = false
                    exportingVideo = false
                    busy = false
                }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val usePhotoOptions = !codeMode && mode != NativeCamera.MODE_VIDEO && !scanMode && !raw && !panorama
    val highResolutionActive = usePhotoOptions && highResolution
    val activePhotoEffect = if (usePhotoOptions) photoEffect else CameraPhotoEffect.None
    val macroActive = usePhotoOptions && macro
    val previewFilter = if (usePhotoOptions) photoFilter else 0
    val previewLut = if (usePhotoOptions) colorLut else null
    LaunchedEffect(preview, previewLut, previewFilter) {
        if (Build.VERSION.SDK_INT >= 33) {
            val effect = withContext(Dispatchers.Default) { previewLut?.let { runCatching { cameraLutPreview(it) }.getOrNull() } }
            val filter = if (previewFilter == 0) null else android.graphics.RenderEffect.createColorFilterEffect(
                android.graphics.ColorMatrixColorFilter(photoFilterMatrix(previewFilter)))
            preview.setRenderEffect(if (effect != null && filter != null) android.graphics.RenderEffect.createChainEffect(effect, filter) else effect ?: filter)
        }
    }
    LaunchedEffect(preview, previewFilter) {
        val paint = if (previewFilter == 0 || Build.VERSION.SDK_INT >= 33) null else android.graphics.Paint().apply {
            colorFilter = android.graphics.ColorMatrixColorFilter(photoFilterMatrix(previewFilter))
        }
        preview.setLayerType(if (paint == null) android.view.View.LAYER_TYPE_NONE else android.view.View.LAYER_TYPE_HARDWARE, paint)
    }
    val burstActive = burstHdr && mode == NativeCamera.MODE_PHOTO && usePhotoOptions && !manual && !flash && !aeLock
    val automaticPhoto = usePhotoOptions && !manual && !flash && !burstActive
    LaunchedEffect(permission, front, mode, rebind, resumed, highResolutionActive, videoOptions, videoMode, creativeVideoQuality, automaticPhoto, lensId) {
        if (!permission || !resumed) return@LaunchedEffect
        ready = false; supported = emptySet(); zoom = 1f; exposure = 0f
        camera.bind(preview, front, mode, highResolutionActive, currentVideoOptions, landscapeVideo, automaticPhoto, lensId,
            onVideoSupport = {
                videoSupport = it
                if ((videoMode == CameraVideoMode.Hyperlapse && !it.stabilization) ||
                    (videoMode == CameraVideoMode.Portrait && !it.portrait)) videoMode = CameraVideoMode.Standard
            }, onReady = {
            supported = it
            if (!camera.manualAvailable) manual = false
            if (camera.camera?.cameraInfo?.hasFlashUnit() != true) flash = false
            if (!camera.aeLockAvailable) aeLock = false
            if (whiteBalance !in camera.awbModes) whiteBalance = android.hardware.camera2.CaptureRequest.CONTROL_AWB_MODE_AUTO
            if (!camera.faceAvailable) faceTrigger = false
            if (!camera.analysisAvailable) { motionTrigger = false; histogram = false }
            if (!camera.macroAvailable) macro = false
            if (mode != NativeCamera.MODE_PHOTO || !camera.rawAvailable) raw = false
            if (mode != NativeCamera.MODE_PHOTO && mode != NativeCamera.MODE_VIDEO && !codeMode && mode !in it) {
                mode = NativeCamera.MODE_PHOTO
            } else ready = true
        }, onHistogram = { bins = it }, onError = { failure ->
            lensId = null
            if (mode == ExtensionMode.HDR || mode == ExtensionMode.NIGHT || mode == ExtensionMode.BOKEH) {
                mode = NativeCamera.MODE_PHOTO
            }
            error(failure)
        })
    }
    LaunchedEffect(codeMode, ready, scanTorch) {
        if (codeMode && ready && camera.camera?.cameraInfo?.hasFlashUnit() == true) {
            camera.camera?.cameraControl?.enableTorch(scanTorch)
        }
    }
    LaunchedEffect(manual, iso, shutter, ready, aeLock, whiteBalance, macroActive, codeMode, focusDiopters) {
        if (ready && !codeMode) camera.manual(manual, iso.toInt(), shutter, aeLock, whiteBalance, macroActive, focusDiopters)
    }
    fun freshLocation(): android.location.Location? {
        if (!geotag || !keepExif || format != "JPEG" || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
        val manager = context.getSystemService(android.location.LocationManager::class.java)
        return runCatching { manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }
            .filter { System.currentTimeMillis() - it.time in 0..600_000 && it.accuracy <= 500f }
            .minByOrNull { it.accuracy } }.getOrNull()
    }
    var retakePage by remember { mutableStateOf<String?>(null) }
    fun capture() {
        if (codeMode || busy || !ready || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        if (Build.VERSION.SDK_INT <= 28 && !hidden && !raw && ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermission(); return
        }
        val token = captures.snapshot()
        if (scanMode) {
            if (scanBusy) return
            val replacement = retakePage
            scanner.prepareCapture(replacement) { file ->
                if (!scanMode || mode != NativeCamera.MODE_PHOTO || !canFinish(token)) {
                    scanner.discardCapture(file)
                    return@prepareCapture
                }
                busy = true
                camera.captureDocument(file, onDone = {
                    if (canFinish(token)) {
                        scanner.acceptCapture(file, replacement); retakePage = null; busy = false; reviewScan = true
                    } else scanner.discardCapture(file)
                }, onError = {
                    if (canFinish(token)) { scanner.failedCapture(file); error(it) }
                    else scanner.discardCapture(file)
                })
            }
            return
        }
        if (mode == NativeCamera.MODE_VIDEO) {
            if (recording) { camera.recording?.stop(); return }
            val withAudio = audio && !videoMode.silent
            if (withAudio && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                microphone.launch(Manifest.permission.RECORD_AUDIO); return
            }
            busy = true
            camera.startVideo(
                currentVideoOptions, withAudio, flash,
                onStarted = { if (canFinish(token)) { busy = false; recording = true } },
                onProcessing = { if (canFinish(token)) { recording = false; busy = true; exportingVideo = true } },
                onDone = { if (canFinish(token)) saved() },
                onError = {
                    if (canFinish(token)) {
                        error(it)
                        scope.launch {
                            recoveryCount = withContext(Dispatchers.IO) { videoRecovery.entries().size }
                            if (recoveryCount > 0) showVideoRecovery = true
                        }
                    }
                },
            )
        } else {
            val photoOptions = if (usePhotoOptions) CameraPhotoOptions(
                lut = colorLut,
                aspect = if (framing != CameraPhotoFraming.Standard && preview.width > 0 && preview.height > 0)
                    framing.aspect(preview.width.toFloat() / preview.height) else null,
                watermark = if (watermarkEnabled) watermark else null,
                filter = photoFilter,
                highResolution = highResolutionActive,
                effect = activePhotoEffect,
                focusY = tiltFocusY,
            ) else CameraPhotoOptions()
            busy = true
            captureJob = scope.launch {
                for (second in timer downTo 1) { countdown = second; delay(1000) }
                countdown = 0
                if (!canFinish(token)) return@launch
                val id = camera.cameraId
                if (raw && id != null && camera.rawAvailable) {
                    val rotation = camera.camera?.cameraInfo?.getSensorRotationDegrees(preview.display?.rotation ?: 0) ?: 0
                    val rawExposure = if (manual && camera.manualAvailable) {
                        CameraRawCapture.Exposure(iso.toInt(), (shutter * 1_000_000.0).toLong(), focusDiopters, whiteBalance)
                    } else null
                    camera.unbind()
                    try { withContext(Dispatchers.IO) { CameraRawCapture.capture(context, id, rotation, rawExposure) }; if (canFinish(token)) saved() }
                    catch (timedOut: TimeoutCancellationException) { if (canFinish(token)) error(timedOut.message.orEmpty()) }
                    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (failure: Exception) { if (canFinish(token)) error(failure.message.orEmpty()) }
                    finally { if (canFinish(token)) rebind++ }
                } else {
                    val frames = try {
                        val ev = camera.camera?.cameraInfo?.exposureState
                        if (burstActive && ev?.isExposureCompensationSupported == true &&
                            ev.exposureCompensationIndex > ev.exposureCompensationRange.lower &&
                            ev.exposureCompensationIndex < ev.exposureCompensationRange.upper) camera.bracketFrames() else emptyList()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        if (cancelled is TimeoutCancellationException && canFinish(token)) error(cancelled.message.orEmpty())
                        throw cancelled
                    } catch (failure: Exception) {
                        if (canFinish(token)) error(failure.message.orEmpty())
                        return@launch
                    }
                    camera.capture(format, keepExif, flash, hidden, freshLocation(), photoOptions.copy(brackets = frames), onDone = { uri ->
                    frames.forEach { it.delete() }
                    if (canFinish(token)) {
                        if (panorama && uri != null) { if (slices.size < 8) slices.add(uri); busy = false } else {
                            if (!hidden && uri != null) lastPhoto = uri.toString()
                            saved(); if (hidden) Toast.makeText(context, I18nR.string.camera_native_hidden_saved, Toast.LENGTH_LONG).show()
                        }
                    }
                }, onError = { failure -> frames.forEach { it.delete() }; if (canFinish(token)) error(failure) })
                }
            }
        }
    }
    SideEffect {
        val canAnalyze = resumed && ready && !busy && !recording && !reviewScan && !settings &&
            !showVideoRecovery && detectedCode == null
        val standardPhoto = mode == NativeCamera.MODE_PHOTO && !raw && !panorama && !scanMode
        camera.onCode = if (canAnalyze && (codeMode || standardPhoto)) ({ detectedCode = it }) else null
        camera.onFace = if (canAnalyze && standardPhoto && faceTrigger) ({ capture() }) else null
        camera.onMotion = if (canAnalyze && standardPhoto && motionTrigger) ({ capture() }) else null
    }
    if (reviewScan) DocumentScannerDialog(scanner, onDismiss = { reviewScan = false }, onCapture = {
        scanMode = true; raw = false; panorama = false; mode = NativeCamera.MODE_PHOTO; reviewScan = false; retakePage = null
    }, onRetake = { page -> retakePage = page; reviewScan = false })
    detectedCode?.let { code ->
        val action = remember(code) { cameraCodeAction(code) }
        val webAddress = action.web
        AlertDialog(
            onDismissRequest = { detectedCode = null },
            containerColor = de.mm20.launcher2.ui.component.virtualAppPopup(),
            title = { TelosCyberHeading {  Text(stringResource(I18nR.string.camera_scan_code))  } },
            text = { androidx.compose.foundation.text.selection.SelectionContainer {
                Text(action.preview, Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()))
            } },
            confirmButton = { if (action.wifi == null) TextButton(onClick = {
                context.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText(code.format.name, action.preview))
                detectedCode = null
            }) { Text(stringResource(I18nR.string.hc_copy)) } },
            dismissButton = { FlowRow {
                action.store?.let { url ->
                    TextButton(onClick = {
                        detectedCode = null
                        backStack.add(de.mm20.launcher2.ui.store.StoreDashboardRoute(addUrl = url))
                    }) { Text(stringResource(I18nR.string.hf_store_title)) }
                }
                action.product?.let { barcode ->
                    TextButton(onClick = {
                        detectedCode = null
                        if (onFoodBarcode != null) onFoodBarcode(barcode)
                        else backStack.add(de.mm20.launcher2.ui.fit.FitDashboardRoute(barcode))
                    }) { Text(stringResource(I18nR.string.fit_food_search_title)) }
                }
                action.wifi?.let { network ->
                    TextButton(onClick = {
                        runCatching { context.startActivity(network.intent()) }
                            .onFailure { message = context.getString(I18nR.string.pdft_error_title) }
                        detectedCode = null
                    }) { Text(stringResource(I18nR.string.hc_open)) }
                }
                if (webAddress != null) TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webAddress)) }
                        .onFailure { message = context.getString(I18nR.string.pdft_error_title) }
                    detectedCode = null
                }) { Text(stringResource(I18nR.string.hc_open)) }
                TextButton(onClick = { detectedCode = null }) { Text(stringResource(I18nR.string.hc_close)) }
            } })
    }
    if (showVideoRecovery) CameraVideoRecoveryDialog(
        store = videoRecovery,
        onCountChanged = { recoveryCount = it },
        onDismiss = { showVideoRecovery = false },
    )
    Scaffold(containerColor = Color.Black, contentColor = Color.White, topBar = {
        TopAppBar(
            title = {
                TelosCyberAppBarTitle(
                    title = stringResource(if (codeMode) I18nR.string.camera_scan_code else I18nR.string.camera_title),
                    titleColor = Color.White,
                )
            },
            navigationIcon = {
            if (backStack.size > 1) {
                IconButton(onClick = { backStack.removeLastOrNull() }) { Icon(painterResource(BaseR.drawable.arrow_back_24px), stringResource(I18nR.string.hc_back), tint = Color.White) }
            }
        }, actions = {
            if (recoveryCount > 0) IconButton(onClick = { showVideoRecovery = true }, enabled = !busy && !recording) {
                BadgedBox(badge = { Badge { Text(recoveryCount.toString()) } }) {
                    Icon(painterResource(BaseR.drawable.save_24px),
                        stringResource(I18nR.string.hc_export_failed) + " · " + stringResource(I18nR.string.camera_mode_video), tint = Color.White)
                }
            }
            if (usePhotoOptions && permission) {
                var framingMenu by remember { mutableStateOf(false) }
                Box {
                    TextButton(onClick = { framingMenu = true }, enabled = !busy && !recording,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
                        Text(cameraFramingLabel(framing), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    TelosDropdownMenu(expanded = framingMenu, onDismissRequest = { framingMenu = false }) {
                        CameraPhotoFraming.entries.forEach { choice ->
                            DropdownMenuItem(text = { Text(cameraFramingLabel(choice)) },
                                onClick = { setFraming(choice); framingMenu = false })
                        }
                    }
                }
            }
            if (!codeMode) IconButton(onClick = { timer = when (timer) { 0 -> 3; 3 -> 5; 5 -> 10; else -> 0 } }, enabled = !recording && !busy) {
                BadgedBox(badge = { if (timer > 0) Badge { Text(timer.toString()) } }) {
                    CameraToggleGlyph(BaseR.drawable.timer_24px, stringResource(I18nR.string.camera_native_timer), timer > 0)
                }
            }
            if (camera.camera?.cameraInfo?.hasFlashUnit() == true) IconButton(
                onClick = { if (codeMode) scanTorch = !scanTorch else flash = !flash },
                enabled = ready && !recording && !busy,
            ) {
                CameraToggleGlyph(
                    BaseR.drawable.bolt_24px, stringResource(if (codeMode) I18nR.string.telos_flashlight_app_label else I18nR.string.camera_native_flash),
                    if (codeMode) scanTorch else flash,
                )
            }
            IconButton(onClick = { reviewScan = true }, enabled = !busy && !recording) {
                BadgedBox(badge = { if (scanPages.isNotEmpty()) Badge { Text(scanPages.size.toString()) } }) {
                    Icon(painterResource(BaseR.drawable.description_24px), stringResource(I18nR.string.camera_scan_pdf), tint = Color.White)
                }
            }
            IconButton(onClick = { settings = true }) { Icon(painterResource(BaseR.drawable.more_vert_24px), stringResource(I18nR.string.camera_native_settings), tint = Color.White) }
        }, colors = TopAppBarDefaults.topAppBarColors(
            containerColor = if (permission) Color.Black.copy(alpha = 0.56f) else Color.Black,
            actionIconContentColor = Color.White,
        ))
    }) { padding ->
        if (!permission) {
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text(stringResource(I18nR.string.camera_need_permission))
                Button(onClick = ::requestPermission) { Text(stringResource(I18nR.string.hc_allow)) }
                AppPermissionSettingsButton { context.openPermissionSettings() }
            }
        } else BoxWithConstraints(Modifier.fillMaxSize()) {
            val cameraWidth = maxWidth
            val cameraHeight = maxHeight
            val landscape = cameraWidth > cameraHeight
            @Composable fun Viewfinder(modifier: Modifier) {
                Box(modifier.background(Color.Black)) {
                    AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize())
                    if (ready && !codeMode) {
                        CameraLevelIndicator(Modifier.align(Alignment.Center))
                    }
                    Box(Modifier.fillMaxSize().pointerInput(ready) {
                        detectTransformGestures { _, _, scale, _ ->
                            val state = camera.camera?.cameraInfo?.zoomState?.value
                            zoom = (zoom * scale).coerceIn(state?.minZoomRatio ?: 1f, state?.maxZoomRatio ?: 4f)
                            camera.zoom(zoom)
                        }
                    }.pointerInput(ready, activePhotoEffect) { detectTapGestures {
                        if (focusDiopters == null) camera.focus(preview, it.x, it.y)
                        if (activePhotoEffect == CameraPhotoEffect.TiltShift && size.height > 0) {
                            tiltFocusY = (it.y / size.height).coerceIn(0f, 1f)
                        }
                    } })
                    if (activePhotoEffect == CameraPhotoEffect.TiltShift && !discreet) Canvas(Modifier.fillMaxSize()) {
                        val dashes = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                        for (edge in listOf(tiltFocusY - .12f, tiltFocusY + .12f)) {
                            if (edge in 0f..1f) drawLine(Color.White.copy(alpha = .8f),
                                Offset(0f, size.height * edge), Offset(size.width, size.height * edge),
                                2.dp.toPx(), pathEffect = dashes)
                        }
                    }
                    if (discreet) Box(Modifier.fillMaxSize().background(Color.Black))
                    if (grid && !discreet) Canvas(Modifier.fillMaxSize()) {
                        for (third in 1..2) {
                            drawLine(Color.White.copy(alpha = .5f), Offset(size.width * third / 3f, 0f), Offset(size.width * third / 3f, size.height), 1.dp.toPx())
                            drawLine(Color.White.copy(alpha = .5f), Offset(0f, size.height * third / 3f), Offset(size.width, size.height * third / 3f), 1.dp.toPx())
                        }
                    }
                    if (histogram && bins.isNotEmpty() && mode == NativeCamera.MODE_PHOTO && !discreet) Canvas(Modifier.align(Alignment.TopStart).padding(12.dp).size(128.dp, 56.dp).background(Color.Black.copy(alpha = .5f))) {
                        bins.forEachIndexed { index, height -> drawRect(Color.White.copy(alpha = .8f), Offset(index * size.width / bins.size, size.height * (1f - height)), Size(size.width / bins.size, size.height * height)) }
                    }
                    if (!discreet && (codeMode && ready || detectedCode != null)) Canvas(Modifier.fillMaxSize()) {
                        drawRect(
                            color = if (detectedCode != null) Color(0xFF00FF66) else Color.White,
                            topLeft = Offset(size.width * 0.15f, size.height * 0.25f),
                            size = Size(size.width * 0.7f, size.height * 0.5f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4.dp.toPx())
                        )
                    }
                    if (countdown > 0) Text(countdown.toString(), Modifier.align(Alignment.Center), style = MaterialTheme.typography.displayLarge, color = Color.White)
                    message?.let { Text(it, Modifier.align(Alignment.TopCenter).padding(top = padding.calculateTopPadding()).background(Color.Black.copy(alpha = .8f)).padding(12.dp), color = Color.White) }
                    if (!ready && message == null) CircularProgressIndicator(Modifier.align(Alignment.Center))
                    if (exportingVideo) Column(
                        Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = .75f)).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(stringResource(I18nR.string.au_viewer_saving), color = Color.White)
                    }
                }
            }
            @Composable fun Controls(modifier: Modifier) {
                Column(modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val modes = buildList<Pair<Int, Int>> {
                                add(NativeCamera.MODE_VIDEO to I18nR.string.camera_mode_video)
                                add(NativeCamera.MODE_PHOTO to I18nR.string.camera_mode_photo)
                                add(NativeCamera.MODE_CODE to I18nR.string.camera_scan_code)
                                if (ExtensionMode.BOKEH in supported) add(ExtensionMode.BOKEH to I18nR.string.camera_mode_portrait)
                                if (ExtensionMode.NIGHT in supported) add(ExtensionMode.NIGHT to I18nR.string.camera_mode_night)
                                if (ExtensionMode.HDR in supported) add(ExtensionMode.HDR to I18nR.string.camera_hdr)
                            }
                            @Composable fun ModeChip(label: String, selected: Boolean, action: () -> Unit) {
                                Surface(
                                    onClick = action, enabled = !recording && !busy,
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                    color = if (selected) Color.White else Color.Transparent,
                                    contentColor = if (selected) Color.Black else Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.heightIn(min = 48.dp).semantics { selectedSemantics = selected },
                                ) {
                                    Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(label.uppercase(), style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                    }
                                }
                            }
                            modes.forEach { (value, label) ->
                                ModeChip(stringResource(label), mode == value && !scanMode && !manual) {
                                    manual = false
                                    message = null
                                    detectedCode = null
                                    scanMode = false
                                    if (value != NativeCamera.MODE_PHOTO) {
                                        raw = false
                                        panorama = false
                                        slices.clear()
                                    }
                                    mode = value
                                }
                            }
                            if (ready && camera.manualAvailable && !scanMode && !panorama) {
                                ModeChip(stringResource(I18nR.string.camera_mode_pro), manual) { manual = !manual }
                            }
                            ModeChip(stringResource(I18nR.string.camera_scan_pdf), scanMode) {
                                manual = false
                                message = null
                                scanMode = !scanMode; raw = false; panorama = false; mode = NativeCamera.MODE_PHOTO
                            }
                        }
                        if (manual && ready && camera.manualAvailable) {
                            if (camera.maxFocusDiopters > 0f) {
                                FilterChip(focusDiopters != null, { focusDiopters = if (focusDiopters == null) 0f else null }, { Text("MF") })
                                focusDiopters?.let { distance ->
                                    Slider(distance.coerceIn(0f, camera.maxFocusDiopters), { focusDiopters = it }, valueRange = 0f..camera.maxFocusDiopters)
                                }
                            }
                            camera.isoRange?.let { range ->
                                Text("${stringResource(I18nR.string.camera_native_iso)} · ${range.clamp(iso.toInt())}", color = Color.White)
                                if (range.upper > range.lower) Slider(iso.coerceIn(range.lower.toFloat(), range.upper.toFloat()),
                                    { iso = it }, valueRange = range.lower.toFloat()..range.upper.toFloat())
                            }
                            camera.exposureRange?.let { range ->
                                val low = range.lower / 1_000_000f
                                val high = minOf(range.upper / 1_000_000f, 30_000f)
                                if (low > 0 && high > low) {
                                    val duration = shutter.coerceIn(low, high)
                                    Text("${stringResource(I18nR.string.camera_native_shutter)} · ${"%.2f".format(duration)} ms", color = Color.White)
                                    Slider(kotlin.math.ln(duration), { shutter = kotlin.math.exp(it) }, valueRange = kotlin.math.ln(low)..kotlin.math.ln(high))
                                }
                            }
                        }
                        val zoomRange = camera.camera?.cameraInfo?.zoomState?.value
                        if (ready && camera.lenses.size > 1) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                camera.lenses.forEach { lens ->
                                    FilterChip(camera.cameraId == lens.id, { lensId = lens.id }, enabled = !busy && !recording,
                                        label = { Text("${"%.1f".format(lens.focalLengthMm)} mm") })
                                }
                            }
                        }
                        val minZoom = zoomRange?.minZoomRatio ?: 1f
                        val maxZoom = zoomRange?.maxZoomRatio?.coerceAtLeast(minZoom + 0.01f) ?: 4f
                        if (ready && zoomRange != null) {
                            val presets = buildList {
                                if (minZoom < 0.95f) add(minZoom)
                                listOf(1f, 2f, 3.5f, 7f).forEach { target ->
                                    if (target in minZoom..zoomRange.maxZoomRatio && none { kotlin.math.abs(it - target) < 0.08f }) {
                                        add(target)
                                    }
                                }
                            }
                            if (presets.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                presets.forEach { target ->
                                    val selected = kotlin.math.abs(zoom - target) < .05f
                                    val label = if (kotlin.math.abs(target - kotlin.math.round(target)) < 0.05f) {
                                        "${kotlin.math.round(target).toInt()}×"
                                    } else {
                                        "${"%.1f".format(target)}×"
                                    }
                                    FilterChip(selected,
                                        { zoom = target; camera.zoom(target) },
                                        { Text(label, fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            labelColor = Color.White,
                                            selectedLabelColor = Color(0xFFF5B841),
                                            selectedContainerColor = Color.Black.copy(alpha = 0.65f),
                                        ))
                                }
                            }
                        }
                        if (ready && zoomRange != null && zoomRange.maxZoomRatio > minZoom) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${"%.1f".format(zoom)}×", color = Color.White)
                            Slider(value = zoom.coerceIn(minZoom, maxZoom), onValueChange = { zoom = it; camera.zoom(it) },
                                modifier = Modifier.weight(1f), valueRange = minZoom..maxZoom, enabled = ready,
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.3f)))
                            val evState = camera.camera?.cameraInfo?.exposureState
                            if (evState?.isExposureCompensationSupported == true) {
                                val ev = exposure * evState.exposureCompensationStep.toFloat()
                                val evText = if (ev > 0.05f) "EV +${"%.1f".format(ev)}" else "EV ${"%.1f".format(ev)}"
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.6f),
                                ) {
                                    Text(
                                        text = evText,
                                        color = if (kotlin.math.abs(ev) > 0.05f) Color(0xFFF5B841) else Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        if (panorama) {
                            Text(stringResource(I18nR.string.camera_native_panorama_hint), color = Color.White, style = MaterialTheme.typography.bodySmall)
                            Button(onClick = {
                                busy = true
                                scope.launch {
                                    try { withContext(Dispatchers.IO) { CameraPanorama.stitch(context, slices.toList()) }; slices.clear(); saved() }
                                    catch (failure: Exception) { error(failure.message.orEmpty()) }
                                }
                            }, enabled = slices.size >= 2 && !busy) { Text(stringResource(I18nR.string.camera_pano_done, slices.size)) }
                        }
                    }
                    if (mode == NativeCamera.MODE_VIDEO && videoMode != CameraVideoMode.Standard) {
                        Text(stringResource(videoMode.label), color = Color.White,
                            modifier = Modifier.background(Color.Black.copy(alpha = .65f)).padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { front = !front }, enabled = !busy && !recording, modifier = Modifier.size(48.dp)) {
                            CameraSwitchGlyph()
                        }
                        val captureLabel = stringResource(if (recording) I18nR.string.camera_native_stop else if (mode == NativeCamera.MODE_VIDEO) I18nR.string.camera_native_record else I18nR.string.camera_native_capture)
                        if (!codeMode) IconButton(onClick = ::capture, enabled = ready && (!busy || recording), modifier = Modifier.size(80.dp).semantics { contentDescription = captureLabel }) {
                            Box(Modifier.size(76.dp)
                                .background(if (recording || mode == NativeCamera.MODE_VIDEO) Color(0xFFEA3038) else Color(0xFFFF7A22), CircleShape), contentAlignment = Alignment.Center) {
                                if (recording) Box(Modifier.size(22.dp).background(Color.White, androidx.compose.foundation.shape.RoundedCornerShape(3.dp)))
                            }
                        }
                        IconButton(onClick = { disabledApps?.let { runCatching { context.startActivity(cameraGalleryIntent(context, it)) } } }, enabled = disabledApps != null && !recording && !busy, modifier = Modifier.size(48.dp)) {
                            Box(Modifier.size(48.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
                                Icon(painterResource(BaseR.drawable.photo_24px), if (lastPhoto == null) stringResource(I18nR.string.camera_native_gallery) else null, tint = Color.White, modifier = Modifier.size(28.dp))
                                if (lastPhoto != null) coil.compose.AsyncImage(model = lastPhoto, contentDescription = stringResource(I18nR.string.camera_native_gallery),
                                    modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                            }
                        }
                    }
                }
            }
            val windowAspect = cameraWidth.value / cameraHeight.value.coerceAtLeast(1f)
            val photoAspect = when {
                mode == NativeCamera.MODE_VIDEO -> (if (videoOptions.cinematic) 21f / 9f else 16f / 9f).let {
                    if (landscapeVideo) it else 1f / it
                }
                usePhotoOptions -> framing.aspect(windowAspect)
                else -> null
            }
            val frame = when {
                photoAspect == null || (usePhotoOptions && framing == CameraPhotoFraming.Full) -> Modifier.fillMaxSize()
                photoAspect >= windowAspect -> Modifier.fillMaxWidth().aspectRatio(photoAspect)
                else -> Modifier.fillMaxHeight().aspectRatio(photoAspect, matchHeightConstraintsFirst = true)
            }
            Viewfinder(frame.align(Alignment.Center))
            Box(Modifier.fillMaxSize().padding(padding)) {
                val translucent = Modifier.background(Color.Black.copy(alpha = 0.56f))
                if (landscape) {
                    Controls(Modifier.align(Alignment.CenterEnd).widthIn(max = minOf(300.dp, cameraWidth * 0.46f))
                        .fillMaxHeight().then(translucent))
                } else {
                    Controls(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .heightIn(max = minOf(280.dp, (cameraHeight - padding.calculateTopPadding() -
                            padding.calculateBottomPadding()).coerceAtLeast(0.dp) * 0.55f)).then(translucent))
                }
            }
        }
    }
    if (settings) TelosBottomSheet(onDismissRequest = { settings = false }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(I18nR.string.camera_native_settings), style = MaterialTheme.typography.titleLarge)
            @Composable fun Toggle(label: Int, value: Boolean, change: (Boolean) -> Unit) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(stringResource(label), Modifier.weight(1f)); Switch(value, change) }
            }
            if (mode == NativeCamera.MODE_PHOTO) {
                val rawSupported = camera.rawAvailable
                if (rawSupported && !hidden) Toggle(I18nR.string.camera_raw, raw) { raw = it; if (it) panorama = false }
                Toggle(I18nR.string.camera_mode_pano, panorama) { panorama = it; if (it) { raw = false; hidden = false } else slices.clear() }
            }
            if (usePhotoOptions) {
                val ev = camera.camera?.cameraInfo?.exposureState
                if (ready && mode == NativeCamera.MODE_PHOTO && !manual && !flash && !aeLock &&
                    ev?.isExposureCompensationSupported == true && ev.exposureCompensationIndex > ev.exposureCompensationRange.lower &&
                    ev.exposureCompensationIndex < ev.exposureCompensationRange.upper) {
                    FilterChip(burstHdr, { burstHdr = !burstHdr }, enabled = !busy, label = {
                        Text(stringResource(I18nR.string.camera_burst, 3) + " HDR")
                    })
                }
                FilterChip(colorLut != null, {
                    if (colorLut != null) colorLut = null else importLut.launch(arrayOf("*/*"))
                }, { Text("LUT (.cube)") })
                CameraCreativePhotoSettings(photoEffect, camera.macroAvailable, macro, enabled = ready && !busy,
                    onEffect = { photoEffect = it }, onMacro = { macro = it })
                CameraPhotoSettings(
                    framing, onFraming = ::setFraming,
                    photoFilter, onFilter = { photoFilter = it; preferences.edit().putInt("photo_filter", it).apply() },
                    highResolution, onHighResolution = { highResolution = it; preferences.edit().putBoolean("photo_high_resolution", it).apply() },
                    watermarkEnabled, onWatermarkEnabled = { watermarkEnabled = it; preferences.edit().putBoolean("photo_watermark", it).apply() },
                    watermark, onWatermark = { watermark = it; preferences.edit().putString("photo_watermark_text", it).apply() },
                    enabled = !busy && !recording,
                )
            }
            if (webcamUrl == null) Button(onClick = {
                webcamStarting = true
                webcam?.close()
                val server = CameraWebcam(context) { preview.bitmap }
                webcam = server
                scope.launch {
                    try {
                        val url = withContext(Dispatchers.IO) { server.start() }
                        if (webcam === server && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) webcamUrl = url
                        else server.close()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        server.close(); throw cancelled
                    } catch (failure: Exception) {
                        server.close()
                        if (webcam === server) {
                            webcam = null
                            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) error(failure.message.orEmpty())
                        }
                    } finally { webcamStarting = false }
                }
            }, enabled = ready && !recording && !busy && !webcamStarting) { Text(stringResource(I18nR.string.camera_webcam_start)) }
            else {
                Text(webcamUrl.orEmpty(), modifier = Modifier.fillMaxWidth())
                Button(onClick = { webcam?.close(); webcam = null; webcamUrl = null }) { Text(stringResource(I18nR.string.camera_webcam_stop)) }
                Text(stringResource(I18nR.string.camera_native_webcam_lan), style = MaterialTheme.typography.bodySmall)
            }
            if (mode == NativeCamera.MODE_PHOTO && !raw && !panorama) {
                if (camera.faceAvailable) Toggle(I18nR.string.camera_native_face_trigger, faceTrigger) { faceTrigger = it }
                if (camera.analysisAvailable) Toggle(I18nR.string.camera_native_motion_trigger, motionTrigger) { motionTrigger = it }
                if (faceTrigger || motionTrigger) Text(stringResource(I18nR.string.camera_native_trigger_hint), style = MaterialTheme.typography.bodySmall)
            }
            if (!raw) {
                Toggle(I18nR.string.camera_hide_folder, hidden) { hidden = it; if (it) panorama = false }
                Toggle(I18nR.string.camera_geotag, geotag) { requested ->
                    geotag = requested
                    if (requested && ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
                if (geotag) Text(stringResource(I18nR.string.camera_native_geo_hint), style = MaterialTheme.typography.bodySmall)
            }
            Toggle(I18nR.string.camera_grid, grid) { grid = it; preferences.edit().putBoolean("grid", it).apply() }
            if (!codeMode && camera.analysisAvailable) Toggle(I18nR.string.camera_native_histogram, histogram) { histogram = it }
            Toggle(I18nR.string.camera_discreet, discreet) { discreet = it }
            if (discreet) Text(stringResource(I18nR.string.camera_native_discreet_hint), style = MaterialTheme.typography.bodySmall)
            if (!codeMode && camera.camera?.cameraInfo?.hasFlashUnit() == true) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(stringResource(I18nR.string.camera_native_flash), Modifier.weight(1f)); Switch(flash, { flash = it }, enabled = !recording) }
            if (mode == NativeCamera.MODE_VIDEO) {
                if (!videoMode.silent) Toggle(I18nR.string.camera_native_audio, audio) { audio = it }
                CameraVideoSettings(currentVideoOptions, videoSupport, enabled = !recording && !busy) {
                    if (it.mode == videoMode) {
                        if (it.mode != CameraVideoMode.Standard) creativeVideoQuality = it.quality
                        videoOptions = videoOptions.copy(
                            quality = if (it.mode == CameraVideoMode.Standard) it.quality else videoOptions.quality,
                            fps = it.fps, cinematic = it.cinematic, hevc = it.hevc,
                        )
                        preferences.edit().putString("video_quality", videoOptions.quality.name).putInt("video_fps", it.fps)
                            .putBoolean("video_cinematic", it.cinematic).putBoolean("video_hevc", it.hevc).apply()
                    }
                    videoMode = it.mode
                    timeSpeed = it.timelapseSpeed
                }
            }
            Text(stringResource(I18nR.string.camera_native_timer))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0, 3, 5, 10).forEach { seconds -> FilterChip(timer == seconds, { timer = seconds }, { Text("${seconds}s") }) } }
            Text(stringResource(I18nR.string.camera_format))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("JPEG", "PNG", "WebP").forEach { value -> FilterChip(format == value, { format = value; preferences.edit().putString("format", value).apply() }, { Text(value) }) } }
            Toggle(I18nR.string.camera_exif, keepExif) { keepExif = it; preferences.edit().putBoolean("exif", it).apply() }
            Text(stringResource(I18nR.string.camera_native_formats), style = MaterialTheme.typography.bodySmall)
            camera.camera?.cameraInfo?.exposureState?.let { state ->
                if (state.isExposureCompensationSupported) {
                    Text(stringResource(I18nR.string.camera_native_exposure))
                    Slider(exposure, { exposure = it; camera.exposure(it.toInt()) }, valueRange = state.exposureCompensationRange.lower.toFloat()..state.exposureCompensationRange.upper.toFloat(), enabled = !manual)
                }
            }
            if (camera.aeLockAvailable) Toggle(I18nR.string.camera_ae_lock, aeLock) { aeLock = it }
            if (camera.awbModes.size > 1) {
                val options = listOf(1 to "Auto", 2 to "2800K", 3 to "4000K", 5 to "5500K", 6 to "6500K", 8 to "7500K").filter { it.first in camera.awbModes }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (value, label) -> FilterChip(whiteBalance == value, { whiteBalance = value }, { Text(stringResource(I18nR.string.camera_wb, if (value == 1) stringResource(I18nR.string.camera_native_auto) else label)) }) }
                }
            }
            if (camera.manualAvailable) {
                Toggle(I18nR.string.camera_native_auto, !manual) { manual = !it }
                if (manual) {
                    camera.isoRange?.let { range -> Text("${stringResource(I18nR.string.camera_native_iso)} · ${iso.toInt()}"); Slider(iso.coerceIn(range.lower.toFloat(), range.upper.toFloat()), { iso = it }, valueRange = range.lower.toFloat()..range.upper.toFloat()) }
                    camera.exposureRange?.let { range ->
                        val low = (range.lower / 1_000_000f).coerceAtLeast(.01f); val high = (range.upper / 1_000_000f).coerceAtMost(30_000f).coerceAtLeast(low + .01f)
                        val actual = shutter.coerceIn(low, high)
                        Text("${stringResource(I18nR.string.camera_native_shutter)} · ${"%.1f".format(actual)}")
                        Slider(kotlin.math.ln(actual), { shutter = kotlin.math.exp(it) },
                            valueRange = kotlin.math.ln(low)..kotlin.math.ln(high))
                        val longExposures = listOf(8, 15, 30).filter { (it * 1000f) in low..high }
                        if (longExposures.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            longExposures.forEach { seconds ->
                                val duration = seconds * 1000f
                                FilterChip(shutter == duration, { shutter = duration }, { Text("${seconds}s") })
                            }
                        }
                    }
                }
            }
            Text(stringResource(I18nR.string.camera_native_capabilities), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CameraToggleGlyph(icon: Int, label: String, enabled: Boolean) {
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), label, tint = if (enabled) Color(0xFFFF8A2B) else Color.White)
        if (!enabled) Canvas(Modifier.matchParentSize()) {
            drawLine(Color.Black, Offset(size.width * 0.13f, size.height * 0.13f), Offset(size.width * 0.87f, size.height * 0.87f), strokeWidth = 4.dp.toPx())
            drawLine(Color.White, Offset(size.width * 0.13f, size.height * 0.13f), Offset(size.width * 0.87f, size.height * 0.87f), strokeWidth = 2.dp.toPx())
        }
    }
}

/** Camera-switch arrows are drawn independently of the app icon. */
@Composable
private fun CameraSwitchGlyph() {
    val label = stringResource(I18nR.string.camera_flip)
    Canvas(Modifier.size(30.dp).semantics { contentDescription = label }) {
        val stroke = 2.dp.toPx()
        drawArc(Color.White, 30f, 145f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawArc(Color.White, 210f, 145f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawCircle(Color.White, size.minDimension * 0.17f)
        val a = androidx.compose.ui.graphics.Path().apply { moveTo(size.width * 0.03f, size.height * 0.52f); lineTo(size.width * 0.03f, size.height * 0.27f); lineTo(size.width * 0.25f, size.height * 0.36f); close() }
        val b = androidx.compose.ui.graphics.Path().apply { moveTo(size.width * 0.97f, size.height * 0.48f); lineTo(size.width * 0.97f, size.height * 0.73f); lineTo(size.width * 0.75f, size.height * 0.64f); close() }
        drawPath(a, Color.White); drawPath(b, Color.White)
    }
}
