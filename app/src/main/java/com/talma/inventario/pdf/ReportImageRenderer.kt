package com.talma.inventario.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

class ReportImageRenderer {

    private companion object {
        const val SEPARATOR_HEIGHT_PX = 18
        const val MAX_COMBINED_HEIGHT_PX = 16000
        const val MAX_COMBINED_WIDTH_PX = 2400
        const val MAX_COMBINED_PIXELS = 24_000_000L
        const val COLOR_SEPARATOR_BG = 0xFFE2E3EA.toInt()
        const val COLOR_SEPARATOR_LINE = 0xFFC8CBD6.toInt()
    }

    fun renderPdfToPng(pdfFile: File, outputPngFile: File, dpiScale: Float = 2.0f): File {
        require(pdfFile.exists() && pdfFile.length() > 0L) {
            "El archivo PDF no existe o está vacío: ${pdfFile.absolutePath}"
        }
        outputPngFile.parentFile?.mkdirs()

        val requestedScale = dpiScale.coerceIn(0.5f, 4.0f)

        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val pageCount = renderer.pageCount
                require(pageCount > 0) { "El PDF no contiene páginas para renderizar." }

                if (pageCount == 1) {
                    val singleBitmap = renderer.openPage(0).use { page ->
                        val w = (page.width * requestedScale).roundToInt()
                            .coerceIn(1, MAX_COMBINED_WIDTH_PX)
                        val scale = w.toFloat() / page.width.toFloat()
                        val h = (page.height * scale).roundToInt()
                            .coerceIn(1, MAX_COMBINED_HEIGHT_PX)
                        renderPageToBitmap(page, w, h)
                    }
                    try {
                        writePng(singleBitmap, outputPngFile)
                    } finally {
                        singleBitmap.recycle()
                    }
                    return outputPngFile
                }

                // Multi-page: measure base dimensions first to compute a safe unified scale
                var maxBaseW = 1
                var sumBaseH = 0
                for (i in 0 until pageCount) {
                    renderer.openPage(i).use { page ->
                        if (page.width > maxBaseW) maxBaseW = page.width
                        sumBaseH += page.height
                    }
                }

                val totalSepPx = (pageCount - 1) * SEPARATOR_HEIGHT_PX
                var effectiveScale = requestedScale
                if (maxBaseW * effectiveScale > MAX_COMBINED_WIDTH_PX) {
                    effectiveScale = MAX_COMBINED_WIDTH_PX.toFloat() / maxBaseW.toFloat()
                }
                val availHeight = (MAX_COMBINED_HEIGHT_PX - totalSepPx).coerceAtLeast(pageCount)
                if (sumBaseH * effectiveScale > availHeight) {
                    effectiveScale = min(effectiveScale, availHeight.toFloat() / sumBaseH.toFloat())
                }
                val projectedPixels = (maxBaseW * effectiveScale).toDouble() *
                    (sumBaseH * effectiveScale + totalSepPx).toDouble()
                if (projectedPixels > MAX_COMBINED_PIXELS.toDouble()) {
                    val shrink = kotlin.math.sqrt(MAX_COMBINED_PIXELS.toDouble() / projectedPixels).toFloat()
                    effectiveScale *= shrink
                }

                val outWidth = (maxBaseW * effectiveScale).roundToInt().coerceAtLeast(1)
                val pageHeights = IntArray(pageCount)
                var outHeight = totalSepPx
                for (i in 0 until pageCount) {
                    renderer.openPage(i).use { page ->
                        val ph = (page.height * effectiveScale).roundToInt().coerceAtLeast(1)
                        pageHeights[i] = ph
                        outHeight += ph
                    }
                }

                val combined = Bitmap.createBitmap(outWidth, outHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                try {
                    val canvas = Canvas(combined)
                    canvas.drawColor(Color.WHITE)

                    val sepBgPaint = Paint().apply {
                        color = COLOR_SEPARATOR_BG
                        style = Paint.Style.FILL
                    }
                    val sepLinePaint = Paint().apply {
                        color = COLOR_SEPARATOR_LINE
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                    }

                    var yOffset = 0
                    for (i in 0 until pageCount) {
                        val pageBitmap = renderer.openPage(i).use { page ->
                            val pw = (page.width * effectiveScale).roundToInt().coerceAtLeast(1)
                            renderPageToBitmap(page, pw, pageHeights[i])
                        }
                        try {
                            val xOffset = ((outWidth - pageBitmap.width) / 2f).coerceAtLeast(0f)
                            canvas.drawBitmap(pageBitmap, xOffset, yOffset.toFloat(), null)
                        } finally {
                            pageBitmap.recycle()
                        }
                        yOffset += pageHeights[i]

                        if (i < pageCount - 1) {
                            val sepTop = yOffset.toFloat()
                            val sepBottom = sepTop + SEPARATOR_HEIGHT_PX
                            canvas.drawRect(0f, sepTop, outWidth.toFloat(), sepBottom, sepBgPaint)
                            canvas.drawLine(0f, sepTop, outWidth.toFloat(), sepTop, sepLinePaint)
                            canvas.drawLine(0f, sepBottom, outWidth.toFloat(), sepBottom, sepLinePaint)
                            yOffset += SEPARATOR_HEIGHT_PX
                        }
                    }

                    writePng(combined, outputPngFile)
                } finally {
                    combined.recycle()
                }
            }
        }

        return outputPngFile
    }

    fun renderPdfPages(pdfFile: File, maxWidthPx: Int = 1240): List<Bitmap> {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return emptyList()
        val targetWidthCap = maxWidthPx.coerceIn(200, MAX_COMBINED_WIDTH_PX)
        val bitmaps = mutableListOf<Bitmap>()

        try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        val pageBitmap = renderer.openPage(i).use { page ->
                            val scale = targetWidthCap.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                            val width = targetWidthCap
                            val height = (page.height * scale).roundToInt().coerceAtLeast(1)
                            renderPageToBitmap(page, width, height)
                        }
                        bitmaps.add(pageBitmap)
                    }
                }
            }
        } catch (_: Exception) {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
            return emptyList()
        }

        return bitmaps
    }

    private fun renderPageToBitmap(page: PdfRenderer.Page, widthPx: Int, heightPx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }

    private fun writePng(bitmap: Bitmap, outputFile: File) {
        FileOutputStream(outputFile).use { fos ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)) {
                "No se pudo comprimir la imagen PNG en ${outputFile.absolutePath}"
            }
            fos.flush()
        }
    }
}
