package com.talma.inventario.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.talma.inventario.ui.settings.S
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface PhotoLoadState {
    data object Loading : PhotoLoadState
    data class Ready(val bitmap: Bitmap) : PhotoLoadState
    data object Error : PhotoLoadState
}

private const val MIN_ZOOM = 1f
private const val DOUBLE_TAP_ZOOM = 2.5f
private const val MAX_ZOOM = 5f
private const val MAX_BITMAP_EDGE_PX = 2048

@Composable
fun PhotoPreviewDialog(
    photoPath: String,
    title: String = S.containerPhotoTitle,
    onDismiss: () -> Unit,
) {
    val strings = S
    val context = LocalContext.current
    val loadState by produceState<PhotoLoadState>(
        initialValue = PhotoLoadState.Loading,
        key1 = photoPath,
    ) {
        value = withContext(Dispatchers.IO) {
            loadOrientedBitmap(context, photoPath)?.let { PhotoLoadState.Ready(it) }
                ?: PhotoLoadState.Error
        }
    }

    var scale by remember(photoPath) { mutableFloatStateOf(MIN_ZOOM) }
    var offset by remember(photoPath) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(candidate: Offset, currentScale: Float): Offset {
        if (currentScale <= MIN_ZOOM || containerSize == IntSize.Zero) return Offset.Zero
        val maxX = (containerSize.width * (currentScale - 1f)) / 2f
        val maxY = (containerSize.height * (currentScale - 1f)) / 2f
        return Offset(
            x = candidate.x.coerceIn(-maxX, maxX),
            y = candidate.y.coerceIn(-maxY, maxY),
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            when (val state = loadState) {
                PhotoLoadState.Loading -> {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                PhotoLoadState.Error -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .widthIn(max = 420.dp)
                            .padding(24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BrokenImage,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.photoLoadError,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                        )
                    }
                }

                is PhotoLoadState.Ready -> {
                    val imageBitmap = remember(state.bitmap) { state.bitmap.asImageBitmap() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { containerSize = it }
                            .pointerInput(photoPath) {
                                detectTapGestures(
                                    onDoubleTap = { tapOffset ->
                                        if (scale > MIN_ZOOM + 0.05f) {
                                            scale = MIN_ZOOM
                                            offset = Offset.Zero
                                        } else {
                                            val targetScale = DOUBLE_TAP_ZOOM
                                            val centerX = size.width / 2f
                                            val centerY = size.height / 2f
                                            val shifted = Offset(
                                                x = (centerX - tapOffset.x) * (targetScale - 1f),
                                                y = (centerY - tapOffset.y) * (targetScale - 1f),
                                            )
                                            scale = targetScale
                                            offset = clampOffset(shifted, targetScale)
                                        }
                                    },
                                )
                            }
                            .pointerInput(photoPath) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(MIN_ZOOM, MAX_ZOOM)
                                    val newOffset = if (newScale > MIN_ZOOM) {
                                        clampOffset(offset + pan, newScale)
                                    } else {
                                        Offset.Zero
                                    }
                                    scale = newScale
                                    offset = newOffset
                                }
                            },
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                },
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 8.dp),
                )

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(42.dp)
                        .background(Color.White.copy(alpha = 0.14f), CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.close,
                        tint = Color.White,
                    )
                }
            }

            if (loadState is PhotoLoadState.Ready) {
                val isZoomed = scale > MIN_ZOOM + 0.05f
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    onClick = {
                        if (isZoomed) {
                            scale = MIN_ZOOM
                            offset = Offset.Zero
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        if (isZoomed) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomOutMap,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "  ${((scale * 100).toInt())}% · ${strings.resetZoom}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium.copy(color = Color.White),
                            )
                        } else {
                            Text(
                                text = strings.zoomHint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color.White.copy(alpha = 0.85f),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun loadOrientedBitmap(context: Context, rawPath: String): Bitmap? {
    if (rawPath.isBlank()) return null
    return runCatching {
        val isContentUri = rawPath.startsWith("content://")
        val resolvedFile = if (!isContentUri) {
            val path = if (rawPath.startsWith("file://")) {
                Uri.parse(rawPath).path ?: rawPath
            } else {
                rawPath
            }
            File(path).takeIf { it.exists() && it.isFile } ?: return null
        } else {
            null
        }

        val uri = if (isContentUri) Uri.parse(rawPath) else null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (resolvedFile != null) {
            BitmapFactory.decodeFile(resolvedFile.absolutePath, bounds)
        } else if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_BITMAP_EDGE_PX)
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }

        val bitmap = if (resolvedFile != null) {
            BitmapFactory.decodeFile(resolvedFile.absolutePath, decodeOptions)
        } else if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOptions)
            }
        } else {
            null
        } ?: return null

        val orientation = if (resolvedFile != null) {
            ExifInterface(resolvedFile.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } else if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } else {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(-1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }

        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        rotated
    }.getOrNull()
}

private fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
    var sampleSize = 1
    val largest = maxOf(width, height)
    while (largest / sampleSize > maxEdge) {
        sampleSize *= 2
    }
    return sampleSize
}
