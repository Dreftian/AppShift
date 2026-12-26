package com.talma.inventario.ui.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.talma.inventario.ui.settings.AppStrings
import com.talma.inventario.ui.settings.S
import com.talma.inventario.ui.theme.TalmaColors
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

private enum class ScanMode(val icon: ImageVector) {
    AUTO(Icons.Rounded.DocumentScanner),
    BARCODE(Icons.Rounded.QrCodeScanner),
    OCR(Icons.Rounded.TextFields),
}

private fun ScanMode.label(strings: AppStrings): String = when (this) {
    ScanMode.AUTO -> strings.scannerModeAuto
    ScanMode.BARCODE -> strings.scannerModeBarcode
    ScanMode.OCR -> strings.scannerModeOcr
}

private enum class DetectionSource {
    BARCODE,
    OCR,
}

private fun DetectionSource.badgeLabel(strings: AppStrings): String = when (this) {
    DetectionSource.BARCODE -> strings.scannerOriginBarcode
    DetectionSource.OCR -> strings.scannerOriginOcr
}

private data class DetectedCode(
    val code: String,
    val source: DetectionSource,
)

private val ULD_REGEX = Regex("""\b([A-Z]{3})\s*(\d{4,5})\s*([A-Z0-9]{2})\b""", RegexOption.IGNORE_CASE)
private val WHITESPACE_REGEX = Regex("""\s+""")
private const val OCR_THROTTLE_MS = 280L
private const val OCR_STABILITY_WINDOW_MS = 2500L
private const val OCR_REQUIRED_HITS = 2
private const val BURST_SAME_CODE_COOLDOWN_MS = 1600L
private const val BURST_FLASH_DURATION_MS = 550L

private class OcrStabilityTracker {
    private var lastCandidate: String? = null
    private var hitCount: Int = 0
    private var lastSeenAtMs: Long = 0L

    @Synchronized
    fun record(candidate: String, nowMs: Long): String? {
        val withinWindow = nowMs - lastSeenAtMs <= OCR_STABILITY_WINDOW_MS
        if (candidate == lastCandidate && withinWindow) {
            hitCount++
        } else {
            lastCandidate = candidate
            hitCount = 1
        }
        lastSeenAtMs = nowMs
        return if (hitCount >= OCR_REQUIRED_HITS) candidate else null
    }

    @Synchronized
    fun reset() {
        lastCandidate = null
        hitCount = 0
        lastSeenAtMs = 0L
    }
}

@Composable
fun CodeScannerScreen(
    onCodeDetected: (String) -> Unit,
    onClose: () -> Unit,
    continuousMode: Boolean = false,
    burstCount: Int = 0,
    lastBurstMessage: String? = null,
    lastBurstIsWarning: Boolean = false,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasRequestedPermission by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        hasRequestedPermission = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !hasRequestedPermission) {
            hasRequestedPermission = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (hasCameraPermission) {
        ScannerCameraContent(
            onCodeDetected = onCodeDetected,
            onClose = onClose,
            continuousMode = continuousMode,
            burstCount = burstCount,
            lastBurstMessage = lastBurstMessage,
            lastBurstIsWarning = lastBurstIsWarning,
        )
    } else {
        CameraPermissionScreen(
            title = if (continuousMode) S.burstScanTitle else S.scannerTitle,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            },
            onClose = onClose,
        )
    }
}

@Composable
private fun ScannerCameraContent(
    onCodeDetected: (String) -> Unit,
    onClose: () -> Unit,
    continuousMode: Boolean,
    burstCount: Int,
    lastBurstMessage: String?,
    lastBurstIsWarning: Boolean,
) {
    val strings = S
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

    var scanMode by remember { mutableStateOf(ScanMode.AUTO) }
    var detectedCode by remember { mutableStateOf<DetectedCode?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var burstFlashSource by remember { mutableStateOf<DetectionSource?>(null) }
    var burstFlashTick by remember { mutableIntStateOf(0) }

    val currentMode by rememberUpdatedState(scanMode)
    val currentContinuousMode by rememberUpdatedState(continuousMode)
    val currentOnCodeDetected by rememberUpdatedState(onCodeDetected)
    val isPaused by rememberUpdatedState(!continuousMode && detectedCode != null)
    val stabilityTracker = remember { OcrStabilityTracker() }
    val lastBurstDispatch = remember { arrayOf<Any?>(null, 0L) }

    LaunchedEffect(burstFlashTick) {
        if (burstFlashTick > 0) {
            delay(BURST_FLASH_DURATION_MS)
            burstFlashSource = null
        }
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val barcodeScanner: BarcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
        BarcodeScanning.getClient(options)
    }
    val textRecognizer: TextRecognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(lifecycleOwner, previewView) {
        val disposed = AtomicBoolean(false)
        var cameraProvider: ProcessCameraProvider? = null
        val lastOcrAttemptMs = longArrayOf(0L)
        val providerFuture = ProcessCameraProvider.getInstance(context)

        providerFuture.addListener(
            {
                if (disposed.get()) return@addListener
                runCatching {
                    val provider = providerFuture.get()
                    cameraProvider = provider

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                            ),
                        )
                        .build()

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        if (disposed.get() || isPaused) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        processFrame(
                            imageProxy = imageProxy,
                            mode = currentMode,
                            barcodeScanner = barcodeScanner,
                            textRecognizer = textRecognizer,
                            lastOcrAttemptMs = lastOcrAttemptMs,
                            stabilityTracker = stabilityTracker,
                            isDisposed = { disposed.get() },
                            onDetected = { code, source ->
                                mainExecutor.execute {
                                    if (disposed.get()) return@execute
                                    if (currentContinuousMode) {
                                        val now = System.currentTimeMillis()
                                        val prevCode = lastBurstDispatch[0] as? String
                                        val prevTime = lastBurstDispatch[1] as? Long ?: 0L
                                        if (code == prevCode && now - prevTime < BURST_SAME_CODE_COOLDOWN_MS) {
                                            return@execute
                                        }
                                        lastBurstDispatch[0] = code
                                        lastBurstDispatch[1] = now
                                        stabilityTracker.reset()
                                        detectedCode = null
                                        burstFlashSource = source
                                        burstFlashTick++
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        currentOnCodeDetected(code)
                                    } else if (detectedCode == null) {
                                        detectedCode = DetectedCode(code, source)
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            },
                        )
                    }

                    val selector = when {
                        provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                            CameraSelector.DEFAULT_BACK_CAMERA
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> error(strings.previewError)
                    }

                    provider.unbindAll()
                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageAnalysis,
                    )
                    boundCamera = camera
                    hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                    cameraError = null
                }.onFailure { throwable ->
                    cameraError = throwable.message ?: strings.previewError
                }
            },
            mainExecutor,
        )

        onDispose {
            disposed.set(true)
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { cameraProvider?.unbindAll() }
            runCatching { barcodeScanner.close() }
            runCatching { textRecognizer.close() }
            analysisExecutor.shutdown()
            boundCamera = null
        }
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        val camera = boundCamera ?: return@LaunchedEffect
        if (camera.cameraInfo.hasFlashUnit()) {
            camera.cameraControl.enableTorch(torchEnabled)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (cameraError == null) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = cameraError.orEmpty(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Text(
                        text = strings.enterManually,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (cameraError == null) {
            ScannerOverlay(
                detectedSource = if (continuousMode) burstFlashSource else detectedCode?.source,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(42.dp)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.close,
                        tint = Color.White,
                    )
                }

                if (continuousMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    ) {
                        Text(
                            text = strings.burstScanTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (burstCount > 0) colors.secondary else Color.White.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = burstCount.toString(),
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (burstCount > 0) colors.onSecondary else Color.White,
                                    fontWeight = FontWeight.Bold,
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                } else {
                    Text(
                        text = strings.scannerTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    )
                }

                IconButton(
                    onClick = { if (hasFlashUnit) torchEnabled = !torchEnabled },
                    enabled = hasFlashUnit,
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            color = if (torchEnabled) colors.secondary else Color.Black.copy(alpha = 0.45f),
                            shape = CircleShape,
                        ),
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = if (torchEnabled) strings.torchOff else strings.torchOn,
                        tint = when {
                            !hasFlashUnit -> Color.White.copy(alpha = 0.35f)
                            torchEnabled -> colors.onSecondary
                            else -> Color.White
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            ScanModeSelector(
                selectedMode = scanMode,
                onSelectMode = { mode ->
                    scanMode = mode
                    stabilityTracker.reset()
                    detectedCode = null
                    lastBurstDispatch[0] = null
                    lastBurstDispatch[1] = 0L
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            )
        }

        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            if (continuousMode) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                ) {
                    AnimatedVisibility(
                        visible = !lastBurstMessage.isNullOrBlank(),
                        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
                    ) {
                        BurstFeedbackBanner(
                            message = lastBurstMessage.orEmpty(),
                            isWarning = lastBurstIsWarning,
                        )
                    }

                    if (cameraError == null) {
                        Button(
                            onClick = onClose,
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.burstFinish,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            } else {
                AnimatedVisibility(
                    visible = detectedCode != null,
                    enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
                ) {
                    detectedCode?.let { result ->
                        DetectedCodeBanner(
                            detected = result,
                            onUseCode = { onCodeDetected(result.code) },
                            onRescan = {
                                stabilityTracker.reset()
                                detectedCode = null
                            },
                            modifier = Modifier.widthIn(max = 520.dp),
                        )
                    }
                }

                if (detectedCode == null && cameraError == null) {
                    TextButton(
                        onClick = onClose,
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Black.copy(alpha = 0.48f)),
                    ) {
                        Text(
                            text = strings.enterManually,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BurstFeedbackBanner(
    message: String,
    isWarning: Boolean,
    modifier: Modifier = Modifier,
) {
    val ext = TalmaColors
    val bgColor = if (isWarning) ext.damageBg else ext.goodBg
    val fgColor = if (isWarning) ext.damageText else ext.goodText
    val icon = if (isWarning) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        contentColor = fgColor,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.28f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = fgColor,
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ScanModeSelector(
    selectedMode: ScanMode,
    onSelectMode: (ScanMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = S
    val colors = MaterialTheme.colorScheme

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.56f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            ScanMode.entries.forEach { mode ->
                val isSelected = mode == selectedMode
                val fg = if (isSelected) colors.onPrimary else Color.White.copy(alpha = 0.85f)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) colors.primary else Color.Transparent)
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = mode.icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = mode.label(strings),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = fg,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerOverlay(
    detectedSource: DetectionSource?,
    modifier: Modifier = Modifier,
) {
    val strings = S
    val colors = MaterialTheme.colorScheme
    val isCodeDetected = detectedSource != null
    val infiniteTransition = rememberInfiniteTransition(label = "scan_line")
    val scanLineProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scan_line_progress",
    )

    val frameColor = if (isCodeDetected) colors.secondary else Color.White
    val hintText = detectedSource?.badgeLabel(strings) ?: strings.scannerHint

    BoxWithConstraints(modifier = modifier) {
        val boxWidthDp = (maxWidth * 0.82f).coerceAtMost(420.dp)
        val boxHeightDp = (boxWidthDp * 0.56f).coerceAtMost(maxHeight * 0.34f)
        val hintTopPadding = (maxHeight / 2f) + (boxHeightDp / 2f) - (maxHeight * 0.03f) + 14.dp

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            val maxBoxPx = 420.dp.toPx()
            val boxWidth = (size.width * 0.82f).coerceAtMost(maxBoxPx)
            val boxHeight = (boxWidth * 0.56f).coerceAtMost(size.height * 0.34f)
            val left = (size.width - boxWidth) / 2f
            val top = (size.height - boxHeight) / 2f - size.height * 0.03f
            val frameRect = Rect(left, top, left + boxWidth, top + boxHeight)
            val cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())

            drawRect(color = Color.Black.copy(alpha = 0.52f))
            drawRoundRect(
                color = Color.Transparent,
                topLeft = frameRect.topLeft,
                size = ComposeSize(frameRect.width, frameRect.height),
                cornerRadius = cornerRadius,
                blendMode = BlendMode.Clear,
            )

            drawRoundRect(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = frameRect.topLeft,
                size = ComposeSize(frameRect.width, frameRect.height),
                cornerRadius = cornerRadius,
                style = Stroke(width = 1.5.dp.toPx()),
            )

            val bracketLen = 26.dp.toPx()
            val bracketStroke = 4.dp.toPx()
            // Top-left
            drawLine(frameColor, Offset(left, top + bracketLen), Offset(left, top + 6.dp.toPx()), bracketStroke, StrokeCap.Round)
            drawLine(frameColor, Offset(left + 6.dp.toPx(), top), Offset(left + bracketLen, top), bracketStroke, StrokeCap.Round)
            // Top-right
            drawLine(frameColor, Offset(frameRect.right - bracketLen, top), Offset(frameRect.right - 6.dp.toPx(), top), bracketStroke, StrokeCap.Round)
            drawLine(frameColor, Offset(frameRect.right, top + 6.dp.toPx()), Offset(frameRect.right, top + bracketLen), bracketStroke, StrokeCap.Round)
            // Bottom-left
            drawLine(frameColor, Offset(left, frameRect.bottom - bracketLen), Offset(left, frameRect.bottom - 6.dp.toPx()), bracketStroke, StrokeCap.Round)
            drawLine(frameColor, Offset(left + 6.dp.toPx(), frameRect.bottom), Offset(left + bracketLen, frameRect.bottom), bracketStroke, StrokeCap.Round)
            // Bottom-right
            drawLine(frameColor, Offset(frameRect.right - bracketLen, frameRect.bottom), Offset(frameRect.right - 6.dp.toPx(), frameRect.bottom), bracketStroke, StrokeCap.Round)
            drawLine(frameColor, Offset(frameRect.right, frameRect.bottom - bracketLen), Offset(frameRect.right, frameRect.bottom - 6.dp.toPx()), bracketStroke, StrokeCap.Round)

            if (!isCodeDetected) {
                val lineY = frameRect.top + 14.dp.toPx() +
                    (frameRect.height - 28.dp.toPx()) * scanLineProgress
                drawLine(
                    color = colors.secondary.copy(alpha = 0.88f),
                    start = Offset(frameRect.left + 14.dp.toPx(), lineY),
                    end = Offset(frameRect.right - 14.dp.toPx(), lineY),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.Black.copy(alpha = 0.58f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = hintTopPadding, start = 20.dp, end = 20.dp),
        ) {
            Text(
                text = hintText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                ),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun DetectedCodeBanner(
    detected: DetectedCode,
    onUseCode: () -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = S
    val colors = MaterialTheme.colorScheme
    val ext = TalmaColors
    val isBarcode = detected.source == DetectionSource.BARCODE
    val badgeBg = if (isBarcode) ext.goodBg else colors.primaryContainer
    val badgeFg = if (isBarcode) ext.goodText else colors.onPrimaryContainer

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        contentColor = colors.onSurface,
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(18.dp),
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg,
                ) {
                    Text(
                        text = detected.source.badgeLabel(strings),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = badgeFg,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = detected.code,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    color = colors.onSurface,
                    letterSpacing = 0.6.sp,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onRescan,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ext.border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = colors.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = strings.rescan,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = onUseCode,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = strings.useCode,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionScreen(
    title: String,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val strings = S
    val colors = MaterialTheme.colorScheme
    val ext = TalmaColors

    Surface(
        color = colors.surface,
        contentColor = colors.onSurface,
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 24.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = title,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = colors.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = strings.cameraPermissionNeeded,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.onSurfaceVariant,
                    ),
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                ) {
                    Text(
                        text = strings.allowCamera,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ext.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                ) {
                    Text(
                        text = strings.openSettings,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                TextButton(onClick = onClose) {
                    Text(
                        text = strings.enterManually,
                        color = ext.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
private fun processFrame(
    imageProxy: ImageProxy,
    mode: ScanMode,
    barcodeScanner: BarcodeScanner,
    textRecognizer: TextRecognizer,
    lastOcrAttemptMs: LongArray,
    stabilityTracker: OcrStabilityTracker,
    isDisposed: () -> Boolean,
    onDetected: (String, DetectionSource) -> Unit,
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null || isDisposed()) {
        imageProxy.close()
        return
    }

    val closed = AtomicBoolean(false)
    fun closeOnce() {
        if (closed.compareAndSet(false, true)) {
            imageProxy.close()
        }
    }

    val inputImage = try {
        InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
    } catch (_: Exception) {
        closeOnce()
        return
    }

    fun runOcr() {
        val now = System.currentTimeMillis()
        if (now - lastOcrAttemptMs[0] < OCR_THROTTLE_MS || isDisposed()) {
            closeOnce()
            return
        }
        lastOcrAttemptMs[0] = now
        try {
            textRecognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    if (!isDisposed()) {
                        val candidate = extractUldCode(visionText)
                        if (candidate != null) {
                            val confirmed = stabilityTracker.record(candidate, System.currentTimeMillis())
                            if (confirmed != null) {
                                onDetected(confirmed, DetectionSource.OCR)
                            }
                        }
                    }
                }
                .addOnCompleteListener {
                    closeOnce()
                }
        } catch (_: Exception) {
            closeOnce()
        }
    }

    when (mode) {
        ScanMode.OCR -> runOcr()

        ScanMode.BARCODE -> {
            try {
                barcodeScanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        if (!isDisposed()) {
                            val code = extractBarcodeValue(barcodes)
                            if (code != null) {
                                onDetected(code, DetectionSource.BARCODE)
                            }
                        }
                    }
                    .addOnCompleteListener {
                        closeOnce()
                    }
            } catch (_: Exception) {
                closeOnce()
            }
        }

        ScanMode.AUTO -> {
            try {
                barcodeScanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        if (isDisposed()) {
                            closeOnce()
                            return@addOnSuccessListener
                        }
                        val code = extractBarcodeValue(barcodes)
                        if (code != null) {
                            onDetected(code, DetectionSource.BARCODE)
                            closeOnce()
                        } else {
                            runOcr()
                        }
                    }
                    .addOnFailureListener {
                        closeOnce()
                    }
                    .addOnCanceledListener {
                        closeOnce()
                    }
            } catch (_: Exception) {
                closeOnce()
            }
        }
    }
}

private fun extractBarcodeValue(barcodes: List<Barcode>): String? {
    for (barcode in barcodes) {
        val raw = barcode.rawValue?.trim().orEmpty()
        if (raw.isEmpty()) continue
        val normalizedCandidate = normalizeUldIfExact(raw)
        return normalizedCandidate ?: raw
    }
    return null
}

private fun extractUldCode(visionText: Text): String? {
    for (block in visionText.textBlocks) {
        for (line in block.lines) {
            val sanitized = line.text.replace('-', ' ')
            val match = ULD_REGEX.find(sanitized)
            if (match != null) {
                return match.value.replace(WHITESPACE_REGEX, "").uppercase()
            }
        }
    }
    val fullSanitized = visionText.text.replace('-', ' ')
    val fallback = ULD_REGEX.find(fullSanitized)
    return fallback?.value?.replace(WHITESPACE_REGEX, "")?.uppercase()
}

private fun normalizeUldIfExact(raw: String): String? {
    val sanitized = raw.replace('-', ' ').trim()
    val match = ULD_REGEX.matchEntire(sanitized) ?: return null
    return match.value.replace(WHITESPACE_REGEX, "").uppercase()
}
