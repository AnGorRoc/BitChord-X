package com.music.bitchord.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.Image
import android.media.ImageReader
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.music.bitchord.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Fullscreen or modal QR code scanner for joining Listen Together & Spotify Jam sessions.
 * Supports live camera feed, gallery image selection, and clipboard paste.
 */
@Composable
fun QrScannerDialog(
    onDismiss: () -> Unit,
    onScanned: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val decoded = decodeQrFromUri(context, uri)
                if (!decoded.isNullOrBlank()) {
                    onScanned(decoded)
                    onDismiss()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                CameraPreview(
                    modifier = Modifier.fillMaxSize(),
                    onQrDetected = { result ->
                        onScanned(result)
                        onDismiss()
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.listen_together_camera_permission_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.listen_together_camera_permission_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text(stringResource(R.string.listen_together_grant_permission))
                    }
                }
            }

            // QR Target Box Overlay
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
            )

            // Top bar controls (close)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cancel),
                        tint = Color.White
                    )
                }

                Text(
                    text = stringResource(R.string.listen_together_scan_qr_prompt),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )

                Spacer(Modifier.size(48.dp))
            }

            // Bottom actions (Gallery & Paste)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 36.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pick from gallery
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .background(Color.White.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.PhotoLibrary,
                            contentDescription = stringResource(R.string.listen_together_gallery_qr),
                            tint = Color.White
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.listen_together_gallery_qr),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }

                // Paste from clipboard
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        val text = cm?.primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
                        if (text.isNotBlank()) {
                            onScanned(text)
                            onDismiss()
                        }
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .background(Color.White.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.ContentPaste,
                            contentDescription = stringResource(R.string.listen_together_paste_link),
                            tint = Color.White
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.listen_together_paste_link),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraPreview(
    modifier: Modifier = Modifier,
    onQrDetected: (String) -> Unit,
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var cameraDevice by remember { mutableStateOf<CameraDevice?>(null) }
    var captureSession by remember { mutableStateOf<CameraCaptureSession?>(null) }
    var imageReader by remember { mutableStateOf<ImageReader?>(null) }
    var previewSize by remember { mutableStateOf<Size?>(null) }
    var sensorOrientation by remember { mutableStateOf(90) }
    var backgroundHandler by remember { mutableStateOf<Handler?>(null) }

    val isScanning = remember { AtomicBoolean(true) }
    val isDisposed = remember { AtomicBoolean(false) }

    DisposableEffect(Unit) {
        val thread = HandlerThread("CameraBackground").apply { start() }
        backgroundHandler = Handler(thread.looper)

        onDispose {
            isDisposed.set(true)
            isScanning.set(false)
            runCatching { captureSession?.close() }
            runCatching { cameraDevice?.close() }
            runCatching { imageReader?.close() }
            captureSession = null
            cameraDevice = null
            imageReader = null
            thread.quitSafely()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        openCamera(
                            context = context,
                            textureView = this@apply,
                            viewWidth = width,
                            viewHeight = height,
                            handler = backgroundHandler,
                            mainHandler = mainHandler,
                            isDisposed = isDisposed,
                            isScanning = isScanning,
                            onQrDetected = onQrDetected,
                            onConfigured = { dev, session, reader, chosenSize, orientation ->
                                cameraDevice = dev
                                captureSession = session
                                imageReader = reader
                                previewSize = chosenSize
                                sensorOrientation = orientation
                            }
                        )
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                        previewSize?.let { size ->
                            configureTransform(this@apply, width, height, size, sensorOrientation, context)
                        }
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        }
    )
}

private fun getDisplayRotation(context: Context): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.display?.rotation ?: Surface.ROTATION_0
    } else {
        @Suppress("DEPRECATION")
        (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation
            ?: Surface.ROTATION_0
    }
}

private fun chooseOptimalSize(
    choices: Array<Size>,
    viewWidth: Int,
    viewHeight: Int,
    sensorOrientation: Int,
    displayRotation: Int,
    maxWidth: Int = 1920,
    maxHeight: Int = 1080,
): Size {
    val displayDegrees = when (displayRotation) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }
    val swapped = ((sensorOrientation - displayDegrees + 360) % 180) != 0
    val targetW = if (swapped) viewHeight else viewWidth
    val targetH = if (swapped) viewWidth else viewHeight
    val targetRatio = if (targetH > 0) targetW.toDouble() / targetH.toDouble() else 16.0 / 9.0

    val bounded = choices.filter { it.width <= maxWidth && it.height <= maxHeight }
    val pool = bounded.ifEmpty { choices.toList() }

    return pool.minWithOrNull(
        compareBy<Size> { abs((it.width.toDouble() / it.height.toDouble()) - targetRatio) }
            .thenByDescending { min(it.width, it.height) >= 720 }
            .thenByDescending { it.width.toLong() * it.height.toLong() }
    ) ?: choices.first()
}

private fun configureTransform(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    previewSize: Size,
    sensorOrientation: Int,
    context: Context,
) {
    if (viewWidth <= 0 || viewHeight <= 0) return

    val rotation = getDisplayRotation(context)
    val matrix = Matrix()
    val viewRect = RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat())
    val centerX = viewRect.centerX()
    val centerY = viewRect.centerY()

    if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270) {
        val bufferRect = RectF(0f, 0f, previewSize.height.toFloat(), previewSize.width.toFloat())
        bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
        matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
        val scale = max(
            viewHeight.toFloat() / previewSize.height.toFloat(),
            viewWidth.toFloat() / previewSize.width.toFloat()
        )
        matrix.postScale(scale, scale, centerX, centerY)
        matrix.postRotate((90 * (rotation - 2)).toFloat(), centerX, centerY)
    } else {
        val displayDegrees = if (rotation == Surface.ROTATION_180) 180 else 0
        val relativeRotation = (sensorOrientation - displayDegrees + 360) % 360
        val contentWidth: Float
        val contentHeight: Float
        if (relativeRotation == 90 || relativeRotation == 270) {
            contentWidth = previewSize.height.toFloat()
            contentHeight = previewSize.width.toFloat()
        } else {
            contentWidth = previewSize.width.toFloat()
            contentHeight = previewSize.height.toFloat()
        }

        val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
        val contentRatio = contentWidth / contentHeight
        val scaleX: Float
        val scaleY: Float
        if (contentRatio > viewRatio) {
            scaleX = contentRatio / viewRatio
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewRatio / contentRatio
        }
        matrix.setScale(scaleX, scaleY, centerX, centerY)
        if (rotation == Surface.ROTATION_180) {
            matrix.postRotate(180f, centerX, centerY)
        }
    }

    textureView.setTransform(matrix)
}

private fun openCamera(
    context: Context,
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    handler: Handler?,
    mainHandler: Handler,
    isDisposed: AtomicBoolean,
    isScanning: AtomicBoolean,
    onQrDetected: (String) -> Unit,
    onConfigured: (CameraDevice, CameraCaptureSession, ImageReader, Size, Int) -> Unit,
) {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
    val cameraId = manager.cameraIdList.firstOrNull { id ->
        val facing = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
        facing == CameraCharacteristics.LENS_FACING_BACK
    } ?: manager.cameraIdList.firstOrNull() ?: return

    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return

    val characteristics = manager.getCameraCharacteristics(cameraId)
    val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return
    val sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
    val displayRotation = getDisplayRotation(context)

    val previewChoices = map.getOutputSizes(SurfaceTexture::class.java) ?: return
    val previewSize = chooseOptimalSize(
        choices = previewChoices,
        viewWidth = viewWidth,
        viewHeight = viewHeight,
        sensorOrientation = sensorOrientation,
        displayRotation = displayRotation,
        maxWidth = 1920,
        maxHeight = 1080,
    )

    val yuvChoices = map.getOutputSizes(ImageFormat.YUV_420_888) ?: previewChoices
    val analysisSize = chooseOptimalSize(
        choices = yuvChoices,
        viewWidth = viewWidth,
        viewHeight = viewHeight,
        sensorOrientation = sensorOrientation,
        displayRotation = displayRotation,
        maxWidth = 1280,
        maxHeight = 960,
    )

    val afModes = characteristics.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
    val afMode = when {
        afModes?.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE) == true ->
            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
        afModes?.contains(CaptureRequest.CONTROL_AF_MODE_AUTO) == true ->
            CaptureRequest.CONTROL_AF_MODE_AUTO
        else -> null
    }

    mainHandler.post {
        if (!isDisposed.get()) {
            configureTransform(textureView, viewWidth, viewHeight, previewSize, sensorOrientation, context)
        }
    }

    manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
        override fun onOpened(camera: CameraDevice) {
            if (isDisposed.get()) {
                camera.close()
                return
            }
            val texture = textureView.surfaceTexture ?: run {
                camera.close()
                return
            }
            texture.setDefaultBufferSize(previewSize.width, previewSize.height)
            val previewSurface = Surface(texture)

            val reader = ImageReader.newInstance(
                analysisSize.width,
                analysisSize.height,
                ImageFormat.YUV_420_888,
                2
            )
            val qrReader = QRCodeReader()
            var yBuffer = ByteArray(analysisSize.width * analysisSize.height)
            var lastDecodeMs = 0L
            var frameCounter = 0

            reader.setOnImageAvailableListener({ imgReader ->
                val image = runCatching { imgReader.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                try {
                    if (!isScanning.get() || isDisposed.get()) return@setOnImageAvailableListener
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastDecodeMs < 30L) return@setOnImageAvailableListener
                    lastDecodeMs = now
                    frameCounter++

                    val yBytes = extractYPlane(image, yBuffer)
                    if (yBytes.size != yBuffer.size) {
                        yBuffer = yBytes
                    }
                    val source = PlanarYUVLuminanceSource(
                        yBytes,
                        image.width,
                        image.height,
                        0,
                        0,
                        image.width,
                        image.height,
                        false
                    )
                    // Fast pass every frame; run TRY_HARDER + inverted fallback every 3rd frame
                    // so normal QRs resolve immediately without losing robustness on angled/dim QRs.
                    val tryHarderPass = (frameCounter % 3) == 0
                    val decoded = decodeQrFromLuminance(
                        reader = qrReader,
                        source = source,
                        tryHarder = tryHarderPass,
                        tryInverted = tryHarderPass,
                    )
                    if (!decoded.isNullOrBlank() && isScanning.compareAndSet(true, false)) {
                        mainHandler.post {
                            if (!isDisposed.get()) {
                                onQrDetected(decoded)
                            }
                        }
                    }
                } finally {
                    image.close()
                }
            }, handler)

            val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(previewSurface)
                addTarget(reader.surface)
                set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                if (afMode != null) {
                    set(CaptureRequest.CONTROL_AF_MODE, afMode)
                }
            }

            @Suppress("DEPRECATION")
            camera.createCaptureSession(
                listOf(previewSurface, reader.surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (isDisposed.get()) {
                            runCatching { session.close() }
                            runCatching { camera.close() }
                            runCatching { reader.close() }
                            return
                        }
                        runCatching {
                            session.setRepeatingRequest(builder.build(), null, handler)
                            onConfigured(camera, session, reader, previewSize, sensorOrientation)
                        }.onFailure {
                            runCatching { session.close() }
                            runCatching { camera.close() }
                            runCatching { reader.close() }
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        runCatching { reader.close() }
                        runCatching { camera.close() }
                    }
                },
                handler
            )
        }

        override fun onDisconnected(camera: CameraDevice) {
            camera.close()
        }

        override fun onError(camera: CameraDevice, error: Int) {
            camera.close()
        }
    }, handler)
}

private fun extractYPlane(image: Image, reuseBuffer: ByteArray): ByteArray {
    val plane = image.planes[0]
    val buffer = plane.buffer
    buffer.rewind()
    val width = image.width
    val height = image.height
    val rowStride = plane.rowStride
    val requiredSize = width * height
    val out = if (reuseBuffer.size == requiredSize) reuseBuffer else ByteArray(requiredSize)

    if (rowStride == width) {
        buffer.get(out, 0, min(requiredSize, buffer.remaining()))
    } else {
        var offset = 0
        for (row in 0 until height) {
            val rowStart = row * rowStride
            if (rowStart >= buffer.limit()) break
            buffer.position(rowStart)
            val toRead = min(width, buffer.remaining())
            buffer.get(out, offset, toRead)
            offset += width
        }
    }
    return out
}

private val FAST_QR_HINTS: Map<DecodeHintType, Any> = mapOf(
    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
)

private val HARDER_QR_HINTS: Map<DecodeHintType, Any> = mapOf(
    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
    DecodeHintType.TRY_HARDER to true,
)

private fun decodeQrFromLuminance(
    reader: QRCodeReader,
    source: LuminanceSource,
    tryHarder: Boolean,
    tryInverted: Boolean,
): String? {
    val fastResult = runCatching {
        reader.decode(BinaryBitmap(HybridBinarizer(source)), FAST_QR_HINTS).text
    }.getOrNull()
    reader.reset()
    if (!fastResult.isNullOrBlank()) return fastResult

    if (tryHarder) {
        val harderResult = runCatching {
            reader.decode(BinaryBitmap(HybridBinarizer(source)), HARDER_QR_HINTS).text
        }.getOrNull()
        reader.reset()
        if (!harderResult.isNullOrBlank()) return harderResult
    }

    if (tryInverted) {
        val invertedHints = if (tryHarder) HARDER_QR_HINTS else FAST_QR_HINTS
        val inverted = runCatching {
            reader.decode(BinaryBitmap(HybridBinarizer(source.invert())), invertedHints).text
        }.getOrNull()
        reader.reset()
        if (!inverted.isNullOrBlank()) return inverted
    }

    return null
}

private fun decodeQrBitmap(bitmap: Bitmap): String? {
    return runCatching {
        val maxDim = max(bitmap.width, bitmap.height)
        val targetBitmap = if (maxDim > 1600) {
            val scale = 1600f / maxDim.toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                max(1, (bitmap.width * scale).toInt()),
                max(1, (bitmap.height * scale).toInt()),
                true
            )
        } else {
            bitmap
        }
        val width = targetBitmap.width
        val height = targetBitmap.height
        val pixels = IntArray(width * height)
        targetBitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        if (targetBitmap !== bitmap) {
            targetBitmap.recycle()
        }
        val source = RGBLuminanceSource(width, height, pixels)
        decodeQrFromLuminance(
            reader = QRCodeReader(),
            source = source,
            tryHarder = true,
            tryInverted = true,
        )
    }.getOrNull()
}

private suspend fun decodeQrFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
                val maxDim = max(info.size.width, info.size.height)
                if (maxDim > 1600) {
                    val scale = 1600f / maxDim.toFloat()
                    decoder.setTargetSize(
                        max(1, (info.size.width * scale).toInt()),
                        max(1, (info.size.height * scale).toInt()),
                    )
                }
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        decodeQrBitmap(bitmap)
    }.getOrNull()
}
