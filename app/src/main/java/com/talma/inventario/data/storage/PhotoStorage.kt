package com.talma.inventario.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.talma.inventario.domain.util.DateTimeUtils
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PhotoStorage(private val context: Context) {
    private val appContext: Context = context.applicationContext

    private val photosDir: File
        get() = File(appContext.filesDir, PHOTOS_DIR_NAME).apply { mkdirs() }

    private val cameraCacheDir: File
        get() = File(appContext.cacheDir, CAMERA_DIR_NAME).apply { mkdirs() }

    fun createTempCameraFile(): File {
        val timestamp = DateTimeUtils.formatFileTimestamp(DateTimeUtils.nowMillis())
        val suffix = UUID.randomUUID().toString().take(8)
        return File(cameraCacheDir, "cam_${timestamp}_$suffix.jpg")
    }

    fun getCameraContentUri(file: File): Uri {
        val authority = "${appContext.packageName}.fileprovider"
        return FileProvider.getUriForFile(appContext, authority, file)
    }

    suspend fun persistPhotoFromUri(uri: Uri): String = withContext(Dispatchers.IO) {
        val bounds = decodeBoundsFromUri(uri)
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIMENSION)
        val decoded = decodeBitmapFromUri(uri, sampleSize)
            ?: throw IOException("No se pudo decodificar la imagen desde $uri")

        val orientation = readExifOrientationFromUri(uri)
        saveProcessedBitmap(decoded, orientation)
    }

    suspend fun persistPhotoFromFile(source: File): String = withContext(Dispatchers.IO) {
        if (!source.exists()) {
            throw IOException("El archivo de imagen no existe: ${source.absolutePath}")
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIMENSION)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(source.absolutePath, options)
            ?: throw IOException("No se pudo decodificar la imagen desde ${source.absolutePath}")

        val orientation = readExifOrientationFromFile(source)
        val savedPath = saveProcessedBitmap(decoded, orientation)
        deleteIfInsideCameraCache(source)
        savedPath
    }

    fun deletePhoto(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    fun loadBitmap(path: String?, maxDimension: Int = DEFAULT_LOAD_DIMENSION): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null

        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val sampleSize = calculateInSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                maxDimension.coerceAtLeast(1),
            )
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun saveProcessedBitmap(decoded: Bitmap, exifOrientation: Int): String {
        var current: Bitmap = decoded
        try {
            val rotated = applyExifOrientation(current, exifOrientation)
            if (rotated !== current) {
                current.recycle()
                current = rotated
            }

            val scaled = scaleDownIfNeeded(current, MAX_IMAGE_DIMENSION)
            if (scaled !== current) {
                current.recycle()
                current = scaled
            }

            val destFile = File(photosDir, "uld_${UUID.randomUUID()}.jpg")
            try {
                FileOutputStream(destFile).use { output ->
                    val compressed = current.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
                    if (!compressed) {
                        throw IOException("No se pudo comprimir la foto en ${destFile.absolutePath}")
                    }
                    output.flush()
                }
            } catch (e: Exception) {
                if (destFile.exists()) destFile.delete()
                throw e
            }
            return destFile.absolutePath
        } finally {
            if (!current.isRecycled) {
                current.recycle()
            }
        }
    }

    private fun decodeBoundsFromUri(uri: Uri): BitmapFactory.Options {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        } ?: throw IOException("No se pudo abrir la imagen desde $uri")
        return options
    }

    private fun decodeBitmapFromUri(uri: Uri, sampleSize: Int): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return appContext.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        }
    }

    private fun readExifOrientationFromUri(uri: Uri): Int = runCatching {
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun readExifOrientationFromFile(file: File): Int = runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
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
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val currentMax = max(bitmap.width, bitmap.height)
        if (currentMax <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / currentMax.toFloat()
        val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        while (largest / (inSampleSize * 2) >= maxDimension) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun deleteIfInsideCameraCache(file: File) {
        runCatching {
            val cacheRoot = cameraCacheDir.canonicalPath
            val sourcePath = file.canonicalPath
            if (sourcePath.startsWith(cacheRoot + File.separator) && file.exists()) {
                file.delete()
            }
        }
    }

    companion object {
        private const val PHOTOS_DIR_NAME = "photos"
        private const val CAMERA_DIR_NAME = "camera"
        private const val MAX_IMAGE_DIMENSION = 1600
        private const val DEFAULT_LOAD_DIMENSION = 1200
        private const val JPEG_QUALITY = 82
    }
}
