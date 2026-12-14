package org.example.mobile.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.graphics.ImageDecoder
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.example.mobile.R
import org.example.mobile.ui.components.AccentGradients
import org.example.mobile.core.qr.QrDecoder
import org.example.mobile.ui.components.EmptyState
import org.example.mobile.ui.components.ErrorBanner
import org.example.mobile.ui.theme.SecuritySpacing
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * SRS 5.4: decoding happens on this phone with ZXing ([QrDecoder]); no network use. The camera is used only
 * while this screen is visible, frames are never stored, and the decoded payload is handed to
 * the rule engine without opening anything (QR-005 / QR-007).
 */
@Composable
fun QrScannerScreen(onPayload: (String) -> Unit) {
    val context = LocalContext.current
    val latestOnPayload by rememberUpdatedState(onPayload)
    var hasPermission by remember { mutableStateOf(context.hasCameraPermission()) }
    var askedOnce by remember { mutableStateOf(false) }
    var galleryError by remember { mutableStateOf(false) }
    val delivered = remember { AtomicBoolean(false) }
    val deliver: (String) -> Unit = { value ->
        if (value.isNotBlank() && delivered.compareAndSet(false, true)) latestOnPayload(value)
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
        askedOnce = true
    }
    val scope = rememberCoroutineScope()
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val value = withContext(Dispatchers.Default) { decodeImage(context, uri) }
                if (value == null) galleryError = true else deliver(value)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    ScreenColumn {
        if (hasPermission) {
            CameraPreview(onDecoded = deliver)
            NoteText(stringResource(R.string.qr_hint))
        } else {
            EmptyState(
                title = stringResource(R.string.qr_permission_title),
                message = stringResource(R.string.qr_permission_body),
                icon = Icons.Outlined.NoPhotography,
                colors = AccentGradients.violet,
            )
            Button(
                onClick = {
                    if (askedOnce) {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            ),
                        )
                    } else {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(if (askedOnce) R.string.action_open_settings else R.string.action_allow_camera))
            }
        }
        if (galleryError) ErrorBanner(stringResource(R.string.qr_no_code_in_image))
        OutlinedButton(
            onClick = {
                galleryError = false
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.Image, null)
            Text(stringResource(R.string.qr_from_image), Modifier.padding(start = SecuritySpacing.xs))
        }
        NoteText(stringResource(R.string.qr_privacy_note))
    }
}

@Composable
private fun CameraPreview(onDecoded: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnDecoded by rememberUpdatedState(onDecoded)
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf(false) }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    DisposableEffect(lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        providerFuture.addListener({
            try {
                val cameraProvider = providerFuture.get()
                provider = cameraProvider
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { proxy -> analyze(proxy)?.let { latestOnDecoded(it) } }
                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
            } catch (_: Exception) {
                cameraError = true
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            provider?.unbindAll()
            executor.shutdown()
        }
    }

    if (cameraError) {
        ErrorBanner(stringResource(R.string.qr_camera_error))
        return
    }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(24.dp)),
    ) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.62f)
                .aspectRatio(1f)
                .border(3.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(20.dp)),
        )
        val hasFlash = camera?.cameraInfo?.hasFlashUnit() == true
        if (hasFlash) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(SecuritySpacing.md),
                horizontalArrangement = Arrangement.Center,
            ) {
                Button(onClick = {
                    torchOn = !torchOn
                    camera?.cameraControl?.enableTorch(torchOn)
                }) {
                    Icon(if (torchOn) Icons.Outlined.FlashOff else Icons.Outlined.FlashOn, null)
                    Text(
                        stringResource(if (torchOn) R.string.qr_torch_off else R.string.qr_torch_on),
                        Modifier.padding(start = SecuritySpacing.xs),
                    )
                }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(SecuritySpacing.xs)) {
        Text(stringResource(R.string.qr_scanning), style = MaterialTheme.typography.titleSmall)
    }
}

/** Decodes the frame's luminance plane and always releases the frame. */
private fun analyze(proxy: ImageProxy): String? = try {
    val plane = proxy.planes.firstOrNull()
    if (plane == null || plane.pixelStride != 1) {
        null
    } else {
        val buffer = plane.buffer.duplicate().apply { rewind() }
        val bytes = ByteArray(buffer.remaining()).also(buffer::get)
        QrDecoder.decodeLuminance(bytes, proxy.width, proxy.height, plane.rowStride)
    }
} catch (_: RuntimeException) {
    null
} finally {
    proxy.close()
}

/** Large photos are scaled down first so decoding stays fast and memory-bounded. */
private fun decodeImage(context: Context, uri: Uri): String? = try {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val longest = maxOf(info.size.width, info.size.height)
        if (longest > MAX_IMAGE_SIDE) {
            val scale = MAX_IMAGE_SIDE.toFloat() / longest
            decoder.setTargetSize(
                (info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1),
            )
        }
    }
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val width = bitmap.width
    val height = bitmap.height
    bitmap.recycle()
    QrDecoder.decodePixels(pixels, width, height)
} catch (_: Exception) {
    null
}

private const val MAX_IMAGE_SIDE = 1600

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
