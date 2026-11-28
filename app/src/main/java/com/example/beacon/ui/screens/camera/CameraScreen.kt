package com.example.beacon.ui.screens.camera

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.CameraSelector
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.beacon.domain.LocationPresentation
import com.example.beacon.domain.RelativeTimeFormatter
import com.example.beacon.domain.model.CaptureMetadata
import com.example.beacon.domain.model.LocationSnapshot
import com.example.beacon.location.AndroidLocationProvider
import com.example.beacon.location.LocationStatus
import com.example.beacon.photo.PhotoFileStore
import com.example.beacon.ui.BeaconViewModel
import com.example.beacon.ui.PendingCaptureState
import com.example.beacon.ui.components.rememberCurrentTimeMillis
import com.example.beacon.ui.theme.BeaconCameraTheme
import com.example.beacon.ui.theme.BeaconSize
import com.example.beacon.ui.theme.BeaconSpacing
import kotlinx.coroutines.delay
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

@Composable
fun CameraScreen(
    viewModel: BeaconViewModel,
    locationProvider: AndroidLocationProvider,
    photoFileStore: PhotoFileStore,
    onClose: () -> Unit,
    onPhotoPrepared: () -> Unit,
) {
    val target by viewModel.captureTarget.collectAsStateWithLifecycle()
    val pending by viewModel.pendingCapture.collectAsStateWithLifecycle()
    val currentOnClose by rememberUpdatedState(onClose)

    if (target == null) {
        LaunchedEffect(Unit) {
            viewModel.showMessage("拍照状态已失效，请重新开始")
            currentOnClose()
        }
        return
    }

    BackHandler {
        viewModel.discardCaptureAndClose()
        onClose()
    }

    LaunchedEffect(pending?.state) {
        if (pending?.state is PendingCaptureState.Ready) {
            onPhotoPrepared()
        }
    }

    BeaconCameraTheme {
        CameraSystemBars()
        CameraPermissionGate(
            onClose = {
                viewModel.discardCaptureAndClose()
                onClose()
            },
            locationProvider = locationProvider,
            targetName = target?.name.orEmpty(),
            pending = pending,
            onRawCapture = { file, metadata ->
                viewModel.processRawCapture(file, metadata)
            },
            photoFileStore = photoFileStore,
            onCaptureError = viewModel::showMessage,
        )
    }
}

@Composable
private fun CameraSystemBars() {
    val context = LocalContext.current
    val view = LocalView.current
    val appSystemBarsUseDarkIcons = !isSystemInDarkTheme()
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = true
        controller?.isAppearanceLightNavigationBars = true
        onDispose {
            controller?.isAppearanceLightStatusBars = appSystemBarsUseDarkIcons
            controller?.isAppearanceLightNavigationBars = appSystemBarsUseDarkIcons
        }
    }
}

@Composable
private fun CameraPermissionGate(
    onClose: () -> Unit,
    locationProvider: AndroidLocationProvider,
    targetName: String,
    pending: com.example.beacon.ui.PendingCapture?,
    onRawCapture: (java.io.File, CaptureMetadata) -> Unit,
    photoFileStore: PhotoFileStore,
    onCaptureError: (String) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var locationGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        cameraGranted = result[Manifest.permission.CAMERA]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED)
        locationGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        if ((!cameraGranted || !locationGranted) && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    if (!cameraGranted) {
        CameraPermissionDenied(
            onRequestPermission = {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.CAMERA,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            onOpenSettings = {
                activity?.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            },
            onClose = onClose,
        )
        return
    }

    val locationStatus by remember(locationGranted) {
        if (locationGranted) {
            locationProvider.observe()
        } else {
            kotlinx.coroutines.flow.flowOf(LocationStatus.PermissionDenied)
        }
    }.collectAsStateWithLifecycle(
        initialValue = if (locationGranted) LocationStatus.Searching else LocationStatus.PermissionDenied,
    )

    CameraCaptureUi(
        targetName = targetName,
        locationStatus = locationStatus,
        pending = pending,
        onClose = onClose,
        onRawCapture = onRawCapture,
        photoFileStore = photoFileStore,
        onCaptureError = onCaptureError,
    )
}

@Composable
private fun CameraCaptureUi(
    targetName: String,
    locationStatus: LocationStatus,
    pending: com.example.beacon.ui.PendingCapture?,
    onClose: () -> Unit,
    onRawCapture: (java.io.File, CaptureMetadata) -> Unit,
    photoFileStore: PhotoFileStore,
    onCaptureError: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val haptic = LocalHapticFeedback.current
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
        }
    }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            this.controller = controller
        }
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var flashAvailable by remember { mutableStateOf(false) }
    var usingFrontCamera by remember { mutableStateOf(false) }
    var frontCameraAvailable by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    val processing = pending != null

    DisposableEffect(lifecycleOwner, controller) {
        var disposed = false
        val initializationFuture = controller.initializationFuture
        initializationFuture.addListener(
            {
                if (!disposed) {
                    runCatching {
                        initializationFuture.get()
                        controller.bindToLifecycle(lifecycleOwner)
                        flashAvailable = controller.cameraInfo?.hasFlashUnit() == true
                        frontCameraAvailable =
                            controller.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                    }.onFailure {
                        cameraError = "无法启动相机：${it.message ?: "未知错误"}"
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            disposed = true
            runCatching { controller.unbind() }
        }
    }

    LaunchedEffect(configuration.orientation, previewView, usingFrontCamera) {
        delay(250L)
        flashAvailable = controller.cameraInfo?.hasFlashUnit() == true
        frontCameraAvailable = runCatching {
            controller.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
        }.getOrDefault(frontCameraAvailable)
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            if (torchEnabled) runCatching { controller.enableTorch(false) }
        }
    }

    fun capture() {
        if (isCapturing || processing) return
        val now = System.currentTimeMillis()
        val frozenLocation = locationStatus.toLocationSnapshot()
        isCapturing = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val rawFile = runCatching { photoFileStore.createRawCaptureFile() }.getOrElse {
            isCapturing = false
            onCaptureError("无法创建照片文件")
            return
        }
        val outputOptions = ImageCapture.OutputFileOptions.Builder(rawFile).build()
        controller.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    isCapturing = false
                    onRawCapture(
                        rawFile,
                        CaptureMetadata(
                            capturedAtEpochMillis = now,
                            location = frozenLocation,
                            address = null,
                            timeZoneId = ZoneId.systemDefault().id,
                        ),
                    )
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    rawFile.delete()
                    onCaptureError("拍照失败，请重试")
                }
            },
        )
    }

    fun switchCamera() {
        if (isCapturing || processing) return
        val nextFront = !usingFrontCamera
        val selector = if (nextFront) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        val available = runCatching { controller.hasCamera(selector) }.getOrDefault(false)
        if (!available) {
            onCaptureError("未找到可切换的摄像头")
            return
        }

        runCatching {
            if (torchEnabled) controller.enableTorch(false)
            torchEnabled = false
            controller.cameraSelector = selector
            controller.setZoomRatio(1f)
        }.onSuccess {
            usingFrontCamera = nextFront
            zoomRatio = 1f
            focusPoint = null
        }.onFailure {
            onCaptureError("无法切换摄像头，请重试")
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .semantics { role = Role.Image },
        ) {
            val landscape = maxWidth > maxHeight
            if (landscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                ) {
                    CameraViewport(
                        previewView = previewView,
                        controller = controller,
                        targetName = targetName,
                        locationStatus = locationStatus,
                        zoomRatio = zoomRatio,
                        onZoomChange = { zoomRatio = it },
                        focusPoint = focusPoint,
                        onFocusPointChange = { focusPoint = it },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    CameraControls(
                        landscape = true,
                        targetName = targetName,
                        locationStatus = locationStatus,
                        torchEnabled = torchEnabled,
                        flashAvailable = flashAvailable,
                        cameraSwitchAvailable = frontCameraAvailable || usingFrontCamera,
                        usingFrontCamera = usingFrontCamera,
                        isCapturing = isCapturing || processing,
                        onClose = onClose,
                        onToggleTorch = {
                            torchEnabled = !torchEnabled
                            controller.enableTorch(torchEnabled)
                        },
                        onCapture = ::capture,
                        onSwitchCamera = ::switchCamera,
                        modifier = Modifier
                            .width(140.dp)
                            .fillMaxHeight(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                ) {
                    CameraTopBar(
                        targetName = targetName,
                        torchEnabled = torchEnabled,
                        flashAvailable = flashAvailable,
                        cameraSwitchAvailable = frontCameraAvailable || usingFrontCamera,
                        usingFrontCamera = usingFrontCamera,
                        onClose = onClose,
                        onToggleTorch = {
                            torchEnabled = !torchEnabled
                            controller.enableTorch(torchEnabled)
                        },
                        onSwitchCamera = ::switchCamera,
                    )
                    CameraViewport(
                        previewView = previewView,
                        controller = controller,
                        targetName = targetName,
                        locationStatus = locationStatus,
                        zoomRatio = zoomRatio,
                        onZoomChange = { zoomRatio = it },
                        focusPoint = focusPoint,
                        onFocusPointChange = { focusPoint = it },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                    LocationStatusRow(locationStatus)
                    ShutterRow(
                        enabled = !isCapturing && !processing,
                        onCapture = ::capture,
                    )
                }
            }

            AnimatedVisibility(
                visible = pending != null || cameraError != null,
                modifier = Modifier.fillMaxSize(),
            ) {
                CaptureOverlay(
                    pending = pending,
                    error = cameraError,
                    onDismissError = { cameraError = null },
                )
            }
        }
    }
}

@Composable
private fun CameraViewport(
    previewView: PreviewView,
    controller: LifecycleCameraController,
    targetName: String,
    locationStatus: LocationStatus,
    zoomRatio: Float,
    onZoomChange: (Float) -> Unit,
    focusPoint: Offset?,
    onFocusPointChange: (Offset?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = rememberCurrentTimeMillis(30_000L)
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(controller, zoomRatio) {
                    detectTapGestures { offset ->
                        onFocusPointChange(offset)
                        runCatching {
                            val point = previewView.meteringPointFactory
                                .createPoint(offset.x, offset.y)
                            controller.cameraControl?.startFocusAndMetering(
                                androidx.camera.core.FocusMeteringAction.Builder(
                                    point,
                                    androidx.camera.core.FocusMeteringAction.FLAG_AF or
                                        androidx.camera.core.FocusMeteringAction.FLAG_AE,
                                ).setAutoCancelDuration(2, java.util.concurrent.TimeUnit.SECONDS)
                                    .build(),
                            )
                        }
                    }
                }
                .pointerInput(controller, zoomRatio) {
                    detectTransformGestures { _, _, gestureZoom, _ ->
                        val zoomState = controller.zoomState.value
                        val minimum = zoomState?.minZoomRatio ?: 1f
                        val maximum = zoomState?.maxZoomRatio ?: 8f
                        val target = (zoomRatio * gestureZoom).coerceIn(minimum, maximum)
                        runCatching { controller.setZoomRatio(target) }
                        onZoomChange(target)
                    }
                },
            update = { it.controller = controller },
        )
        focusPoint?.let { point ->
            LaunchedEffect(point) {
                delay(600L)
                if (focusPoint == point) onFocusPointChange(null)
            }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(0.dp),
            ) {
                val radius = 32.dp.toPx()
                drawCircle(
                    color = Color(0xFFFFC49F),
                    radius = radius,
                    center = Offset(
                        point.x.coerceIn(radius, size.width - radius),
                        point.y.coerceIn(radius, size.height - radius),
                    ),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(BeaconSpacing.sm.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.86f),
            shape = MaterialTheme.shapes.large,
        ) {
            Column(modifier = Modifier.padding(BeaconSpacing.md.dp)) {
                Text(
                    text = targetName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = RelativeTimeFormatter.absolute(now, now),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = BeaconSpacing.xxs.dp),
                )
                Text(
                    text = locationStatus.shortPreviewText(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    modifier = Modifier.padding(top = BeaconSpacing.xxs.dp),
                )
            }
        }
        if (zoomRatio > 1.05f) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(BeaconSpacing.md.dp),
            ) {
                Text(
                    text = String.format(java.util.Locale.US, "%.1f×", zoomRatio),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = BeaconSpacing.sm.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun CameraTopBar(
    targetName: String,
    torchEnabled: Boolean,
    flashAvailable: Boolean,
    cameraSwitchAvailable: Boolean,
    usingFrontCamera: Boolean,
    onClose: () -> Unit,
    onToggleTorch: () -> Unit,
    onSwitchCamera: () -> Unit,
) {
    val contentColor = MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = Modifier
            .fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = BeaconSpacing.sm.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(BeaconSize.minimumTouch.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭相机",
                    tint = contentColor,
                )
            }
            Text(
                text = "拍摄 · $targetName",
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = BeaconSpacing.xs.dp),
            )
            IconButton(
                onClick = onSwitchCamera,
                enabled = cameraSwitchAvailable,
                modifier = Modifier.size(BeaconSize.minimumTouch.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cameraswitch,
                    contentDescription = if (usingFrontCamera) {
                        "切换到后置摄像头"
                    } else {
                        "切换到前置摄像头"
                    },
                    tint = contentColor.copy(alpha = if (cameraSwitchAvailable) 1f else 0.38f),
                )
            }
            IconButton(
                onClick = onToggleTorch,
                enabled = flashAvailable,
                modifier = Modifier.size(BeaconSize.minimumTouch.dp),
            ) {
                Icon(
                    imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = if (torchEnabled) "关闭闪光灯" else "打开闪光灯",
                    tint = contentColor.copy(alpha = if (flashAvailable) 1f else 0.38f),
                )
            }
        }
    }
}

@Composable
private fun CameraControls(
    landscape: Boolean,
    targetName: String,
    locationStatus: LocationStatus,
    torchEnabled: Boolean,
    flashAvailable: Boolean,
    cameraSwitchAvailable: Boolean,
    usingFrontCamera: Boolean,
    isCapturing: Boolean,
    onClose: () -> Unit,
    onToggleTorch: () -> Unit,
    onCapture: () -> Unit,
    onSwitchCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(BeaconSpacing.sm.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onClose, modifier = Modifier.size(BeaconSize.minimumTouch.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭相机")
                }
                Text(
                    text = targetName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    modifier = Modifier.padding(top = BeaconSpacing.sm.dp),
                )
            }
            LocationStatusRow(locationStatus)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeaconSpacing.md.dp),
            ) {
                IconButton(
                    onClick = onToggleTorch,
                    enabled = flashAvailable,
                    modifier = Modifier.size(BeaconSize.minimumTouch.dp),
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = if (torchEnabled) "关闭闪光灯" else "打开闪光灯",
                    )
                }
                IconButton(
                    onClick = onSwitchCamera,
                    enabled = cameraSwitchAvailable,
                    modifier = Modifier.size(BeaconSize.minimumTouch.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = if (usingFrontCamera) {
                            "切换到后置摄像头"
                        } else {
                            "切换到前置摄像头"
                        },
                    )
                }
                ShutterButton(enabled = !isCapturing, onClick = onCapture)
            }
        }
    }
}

@Composable
private fun ShutterRow(
    enabled: Boolean,
    onCapture: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        ShutterButton(enabled = enabled, onClick = onCapture)
    }
}

@Composable
private fun ShutterButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(BeaconSize.shutter.dp)
            .semantics {
                role = Role.Button
                contentDescription = "拍照"
            }
            .border(
                width = 3.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.45f),
                shape = CircleShape,
            )
            .padding(7.dp)
            .border(
                width = 2.dp,
                color = MaterialTheme.colorScheme.surface,
                shape = CircleShape,
            )
            .padding(5.dp),
        contentAlignment = Alignment.Center,
    ) {
        FilledIconButton(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (enabled) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun LocationStatusRow(status: LocationStatus) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = BeaconSpacing.page.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = when (status) {
                LocationStatus.Searching -> Icons.Rounded.LocationSearching
                is LocationStatus.Ready -> Icons.Rounded.MyLocation
                is LocationStatus.LowAccuracy -> Icons.Rounded.MyLocation
                LocationStatus.NoFix,
                LocationStatus.PermissionDenied,
                -> Icons.Rounded.LocationOff
            },
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = status.fullText(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = BeaconSpacing.xs.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun CaptureOverlay(
    pending: com.example.beacon.ui.PendingCapture?,
    error: String?,
    onDismissError: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (error != null) {
                Text(error, style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = onDismissError) { Text("返回相机") }
            } else {
                CircularProgressIndicator()
                Text(
                    text = when (val state = pending?.state) {
                        is PendingCaptureState.Processing -> state.message
                        is PendingCaptureState.Failed -> state.message
                        else -> "正在准备水印"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = BeaconSpacing.md.dp),
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionDenied(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(BeaconSpacing.page.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "需要相机权限",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = BeaconSpacing.lg.dp),
            )
            Text(
                text = "信标只为物品拍摄当前照片，不会访问系统相册。",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = BeaconSpacing.sm.dp),
            )
            Button(
                onClick = onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = BeaconSpacing.lg.dp)
                    .height(BeaconSize.minimumTouch.dp),
            ) {
                Text("允许相机权限")
            }
            TextButton(onClick = onOpenSettings) { Text("打开系统设置") }
            TextButton(onClick = onClose) { Text("返回首页") }
        }
    }
}

private fun LocationStatus.toLocationSnapshot(): LocationSnapshot? = when (this) {
    is LocationStatus.Ready -> snapshot
    is LocationStatus.LowAccuracy -> snapshot
    else -> null
}

private fun LocationStatus.shortPreviewText(): String = when (this) {
    is LocationStatus.Ready -> LocationPresentation.accuracyLabel(snapshot.accuracyMeters)
        ?: "位置已就绪"
    is LocationStatus.LowAccuracy -> LocationPresentation.accuracyLabel(snapshot.accuracyMeters)
        ?: "位置精度较低"
    LocationStatus.Searching -> "定位中…"
    LocationStatus.NoFix -> "未记录地点"
    LocationStatus.PermissionDenied -> "未获得位置"
}

private fun LocationStatus.fullText(): String = when (this) {
    LocationStatus.Searching -> "定位中"
    is LocationStatus.Ready -> "位置已就绪 · " +
        (LocationPresentation.accuracyLabel(snapshot.accuracyMeters) ?: "精度正常")
    is LocationStatus.LowAccuracy -> "位置精度较低 · " +
        (LocationPresentation.accuracyLabel(snapshot.accuracyMeters) ?: "请耐心等待")
    LocationStatus.NoFix -> "未获得位置，仍可拍照保存"
    LocationStatus.PermissionDenied -> "未获得位置（定位权限未开启）"
}
