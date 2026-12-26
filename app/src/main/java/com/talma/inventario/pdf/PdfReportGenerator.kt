package com.talma.inventario.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import com.talma.inventario.R
import com.talma.inventario.domain.model.ContainerCondition
import com.talma.inventario.domain.model.ContainerItem
import com.talma.inventario.domain.model.Inventory
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Generador A4 idéntico a los reportes de referencia de Delta, Air France y KLM en img/:
 * - Sello Talma arriba a la izquierda (x=102pt, y=71pt, w=77pt).
 * - Título centrado: INVENTARIO DE CONTENEDORES.
 * - Metadatos a la izquierda: FECHA: dd/MM/yyyy H:mm:ss y AEROLÍNEA: <NOMBRE>.
 * - Subtítulo: Código de contenedores:
 * - Tabla limpia de 3 columnas iguales (CODIGO | ESTADO | FOTO) con cabecera azul marino #110849.
 * - Filas compactas (~12pt) sin foto para que ~40 contenedores quepan en 1 página, exactamente como
 *   los reportes de referencia; cuando un contenedor tiene foto, su celda FOTO crece y muestra la
 *   imagen real tomada.
 */
class PdfReportGenerator(private val context: Context) {

    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy H:mm:ss", Locale.US)

    // A4 portrait points (exact match to 1130x1600 reference scans)
    private val pageWidth = 595
    private val pageHeight = 842
    private val bottomLimitY = 788f

    // Reference coordinates scaled to 595x842pt
    private val logoX = 102f
    private val logoY = 71f
    private val logoWidth = 77f
    private val titleBaselineY = 176f
    private val metaLeftX = 92f
    private val metaDateBaselineY = 232f
    private val metaAirlineBaselineY = 247f
    private val subheadingBaselineY = 278f
    private val firstPageTableTopY = 303f
    private val contPageTableTopY = 122f

    // 3 equal centered columns matching reference (CODIGO | ESTADO | FOTO)
    private val tableWidth = 360f
    private val tableLeftX = (pageWidth - tableWidth) / 2f
    private val colWidth = tableWidth / 3f
    private val headerHeight = 14.5f
    private val compactRowHeight = 11.9f
    private val photoRowHeight = 62f
    private val photoMaxW = colWidth - 16f
    private val photoMaxH = photoRowHeight - 8f

    // Colors exact to reference images
    private val headerNavy = Color.parseColor("#110849")
    private val titleColor = Color.parseColor("#0F0F0F")
    private val textDark = Color.parseColor("#222222")
    private val damageRed = Color.parseColor("#C62828")
    private val photoBorder = Color.parseColor("#D5D7E0")

    private val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = headerNavy
        style = Paint.Style.FILL
    }

    private val photoBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = photoBorder
        style = Paint.Style.STROKE
        strokeWidth = 0.5f
    }

    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = titleColor
        textSize = 12.2f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textDark
        textSize = 9.2f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private val metaValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textDark
        textSize = 9.2f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    private val subheadingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = titleColor
        textSize = 11.2f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private val tableHeaderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 6.9f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textDark
        textSize = 7.4f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    private val cellDamagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = damageRed
        textSize = 7.4f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    fun generatePdf(inventory: Inventory, outputFile: File): Int {
        outputFile.parentFile?.mkdirs()
        val logoBitmap = loadLogoBitmap()
        val document = PdfDocument()
        var pageCount = 0
        try {
            val items = inventory.containers
            var index = 0
            var pageIndex = 0

            do {
                pageIndex += 1
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                drawLogo(canvas, logoBitmap)

                var y: Float
                if (pageIndex == 1) {
                    drawFirstPageHeader(canvas, inventory)
                    y = firstPageTableTopY
                } else {
                    y = contPageTableTopY
                }

                drawTableHeader(canvas, y)
                y += headerHeight

                while (index < items.size) {
                    val item = items[index]
                    val hasValidPhoto = hasReadableFile(item.photoPath)
                    val rowH = if (hasValidPhoto) photoRowHeight else compactRowHeight
                    if (y + rowH > bottomLimitY && index > 0 && y > (if (pageIndex == 1) firstPageTableTopY else contPageTableTopY) + headerHeight) {
                        break
                    }
                    drawContainerRow(canvas, item, y, rowH, hasValidPhoto)
                    y += rowH
                    index += 1
                }

                document.finishPage(page)
                pageCount = pageIndex
            } while (index < items.size)

            FileOutputStream(outputFile).use { out ->
                document.writeTo(out)
            }
            return pageCount
        } finally {
            document.close()
            logoBitmap?.recycle()
        }
    }

    private fun drawLogo(canvas: Canvas, logoBitmap: Bitmap?) {
        if (logoBitmap == null) return
        val ratio = logoBitmap.height.toFloat() / logoBitmap.width.coerceAtLeast(1).toFloat()
        val destH = logoWidth * ratio
        val dst = RectF(logoX, logoY, logoX + logoWidth, logoY + destH)
        canvas.drawBitmap(logoBitmap, null, dst, logoPaint)
    }

    private fun drawFirstPageHeader(canvas: Canvas, inventory: Inventory) {
        canvas.drawText("INVENTARIO DE CONTENEDORES", pageWidth / 2f, titleBaselineY, titlePaint)

        val dateStr = Instant.ofEpochMilli(inventory.dateTimeMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDateTime()
            .format(dateTimeFormatter)

        drawLabelAndValue(canvas, "FECHA: ", dateStr, metaLeftX, metaDateBaselineY)
        drawLabelAndValue(canvas, "AEROLÍNEA: ", inventory.airline.displayName, metaLeftX, metaAirlineBaselineY)
        canvas.drawText("Código de contenedores:", metaLeftX, subheadingBaselineY, subheadingPaint)
    }

    private fun drawLabelAndValue(canvas: Canvas, label: String, value: String, x: Float, baselineY: Float) {
        canvas.drawText(label, x, baselineY, metaLabelPaint)
        val labelW = metaLabelPaint.measureText(label)
        canvas.drawText(value, x + labelW, baselineY, metaValuePaint)
    }

    private fun drawTableHeader(canvas: Canvas, topY: Float) {
        canvas.drawRect(tableLeftX, topY, tableLeftX + tableWidth, topY + headerHeight, headerBgPaint)
        val baselineY = centeredBaselineY(topY, headerHeight, tableHeaderTextPaint)
        canvas.drawText("CODIGO", tableLeftX + colWidth * 0.5f, baselineY, tableHeaderTextPaint)
        canvas.drawText("ESTADO", tableLeftX + colWidth * 1.5f, baselineY, tableHeaderTextPaint)
        canvas.drawText("FOTO", tableLeftX + colWidth * 2.5f, baselineY, tableHeaderTextPaint)
    }

    private fun drawContainerRow(
        canvas: Canvas,
        item: ContainerItem,
        topY: Float,
        rowHeight: Float,
        hasValidPhoto: Boolean,
    ) {
        val baselineY = centeredBaselineY(topY, rowHeight, cellTextPaint)
        val isDamaged = item.condition == ContainerCondition.MAL_ESTADO
        canvas.drawText(item.code.trim().uppercase(Locale.US), tableLeftX + colWidth * 0.5f, baselineY, cellTextPaint)
        canvas.drawText(
            item.condition.label,
            tableLeftX + colWidth * 1.5f,
            baselineY,
            if (isDamaged) cellDamagePaint else cellTextPaint,
        )

        if (hasValidPhoto) {
            val photo = loadRotatedBitmap(item.photoPath, maxDim = 480)
            if (photo != null) {
                try {
                    val cellCenterX = tableLeftX + colWidth * 2.5f
                    val cellCenterY = topY + rowHeight / 2f
                    val scale = min(photoMaxW / photo.width.toFloat(), photoMaxH / photo.height.toFloat())
                    val drawW = photo.width * scale
                    val drawH = photo.height * scale
                    val dst = RectF(
                        cellCenterX - drawW / 2f,
                        cellCenterY - drawH / 2f,
                        cellCenterX + drawW / 2f,
                        cellCenterY + drawH / 2f,
                    )
                    canvas.drawBitmap(photo, null, dst, bitmapPaint)
                    canvas.drawRect(dst, photoBorderPaint)
                } finally {
                    photo.recycle()
                }
            }
        }
    }

    private fun centeredBaselineY(topY: Float, height: Float, paint: Paint): Float {
        val fm = paint.fontMetrics
        return topY + (height - (fm.descent + fm.ascent)) / 2f
    }

    private fun hasReadableFile(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val f = File(path)
        return f.exists() && f.isFile && f.length() > 0L
    }

    private fun loadLogoBitmap(): Bitmap? {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        return BitmapFactory.decodeResource(context.resources, R.drawable.talma_logo, opts)
    }

    private fun loadRotatedBitmap(path: String?, maxDim: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            val largest = max(bounds.outWidth, bounds.outHeight)
            while (largest / sample > maxDim * 2) sample *= 2
            val decoded = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return null
            val exif = runCatching { ExifInterface(file.absolutePath) }.getOrNull()
            val degrees = when (exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) return decoded
            val matrix = Matrix().apply { postRotate(degrees) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            rotated
        }.getOrNull()
    }
}
