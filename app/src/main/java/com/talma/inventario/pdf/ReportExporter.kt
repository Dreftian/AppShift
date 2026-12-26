package com.talma.inventario.pdf

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.talma.inventario.domain.model.Inventory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class ReportExporter(private val context: Context) {

    private companion object {
        const val REPORTS_DIR_NAME = "reports"
        const val SHARE_CACHE_DIR_NAME = "share"
        const val DOWNLOADS_SUBFOLDER = "TalmaInventario"

        val FILE_TIMESTAMP_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
    }

    private val appContext: Context = context.applicationContext
    private val pdfGenerator = PdfReportGenerator(appContext)
    private val imageRenderer = ReportImageRenderer()
    private val fileProviderAuthority: String = "${appContext.packageName}.fileprovider"

    suspend fun exportPdf(inventory: Inventory): GeneratedReport = withContext(Dispatchers.IO) {
        val outFile = createUniqueReportFile(inventory, ReportFormat.PDF)
        pdfGenerator.generatePdf(inventory, outFile)
        outFile.toGeneratedReport(ReportFormat.PDF)
    }

    suspend fun exportImage(inventory: Inventory): GeneratedReport = withContext(Dispatchers.IO) {
        val tempDir = File(appContext.cacheDir, SHARE_CACHE_DIR_NAME).apply { mkdirs() }
        val tempPdf = File(tempDir, "temp_export_${System.nanoTime()}.pdf")
        val outPng = createUniqueReportFile(inventory, ReportFormat.PNG)
        try {
            pdfGenerator.generatePdf(inventory, tempPdf)
            imageRenderer.renderPdfToPng(tempPdf, outPng, dpiScale = 2.0f)
            outPng.toGeneratedReport(ReportFormat.PNG)
        } finally {
            if (tempPdf.exists()) {
                tempPdf.delete()
            }
        }
    }

    suspend fun saveToDownloads(report: GeneratedReport): Uri? = withContext(Dispatchers.IO) {
        if (!report.file.exists() || report.file.length() <= 0L) return@withContext null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(report)
        } else {
            saveLegacyDownloads(report)
        }
    }

    fun getShareIntent(report: GeneratedReport): Intent {
        val uri = FileProvider.getUriForFile(appContext, fileProviderAuthority, report.file)
        return Intent(Intent.ACTION_SEND).apply {
            type = report.format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, report.name)
            clipData = ClipData.newRawUri(report.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun listSavedReports(): List<GeneratedReport> {
        val dir = reportsDirectory()
        val files = dir.listFiles() ?: return emptyList()
        return files
            .asSequence()
            .filter { it.isFile && it.length() > 0L }
            .mapNotNull { file ->
                val ext = file.extension.lowercase()
                val format = ReportFormat.entries.firstOrNull { it.extension == ext }
                format?.let { file.toGeneratedReport(it) }
            }
            .sortedByDescending { it.modifiedAtMillis }
            .toList()
    }

    fun deleteReport(report: GeneratedReport): Boolean {
        return try {
            if (report.file.exists()) report.file.delete() else false
        } catch (_: SecurityException) {
            false
        }
    }

    fun renderPreviewBitmaps(pdfFile: File, maxWidthPx: Int = 1240): List<Bitmap> {
        return imageRenderer.renderPdfPages(pdfFile, maxWidthPx)
    }

    private fun saveViaMediaStore(report: GeneratedReport): Uri? {
        val resolver = appContext.contentResolver
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOADS_SUBFOLDER"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, report.name)
            put(MediaStore.MediaColumns.MIME_TYPE, report.format.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            val output = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("No se pudo abrir el flujo de descarga.")
            output.use { outStream ->
                FileInputStream(report.file).use { inStream ->
                    inStream.copyTo(outStream)
                }
            }
            val finalizeValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(uri, finalizeValues, null, null)
            uri
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacyDownloads(report: GeneratedReport): Uri? {
        return try {
            val downloadsRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetDir = File(downloadsRoot, DOWNLOADS_SUBFOLDER)
            if (!targetDir.exists() && !targetDir.mkdirs()) return null

            var dest = File(targetDir, report.name)
            if (dest.exists()) {
                val base = dest.nameWithoutExtension
                val ext = dest.extension
                var index = 2
                while (dest.exists()) {
                    dest = File(targetDir, "${base}_$index.$ext")
                    index++
                }
            }

            FileInputStream(report.file).use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            }

            MediaScannerConnection.scanFile(
                appContext,
                arrayOf(dest.absolutePath),
                arrayOf(report.format.mimeType),
                null,
            )
            Uri.fromFile(dest)
        } catch (_: Exception) {
            null
        }
    }

    private fun reportsDirectory(): File = File(appContext.filesDir, REPORTS_DIR_NAME).apply { mkdirs() }

    private fun createUniqueReportFile(inventory: Inventory, format: ReportFormat): File {
        val dir = reportsDirectory()
        val sanitizedAirline = inventory.airline.displayName
            .uppercase()
            .replace(Regex("[^A-Z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "TALMA" }
        val stamp = Instant.ofEpochMilli(inventory.dateTimeMillis)
            .atZone(ZoneId.systemDefault())
            .format(FILE_TIMESTAMP_FORMAT)

        val baseName = "Talma_${sanitizedAirline}_$stamp"
        var candidate = File(dir, "$baseName.${format.extension}")
        var counter = 2
        while (candidate.exists()) {
            candidate = File(dir, "${baseName}_$counter.${format.extension}")
            counter++
        }
        return candidate
    }

    private fun File.toGeneratedReport(format: ReportFormat): GeneratedReport = GeneratedReport(
        file = this,
        format = format,
        name = name,
        sizeBytes = length(),
        modifiedAtMillis = lastModified(),
    )
}
