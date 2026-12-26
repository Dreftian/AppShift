package com.talma.inventario.pdf

import java.io.File

enum class ReportFormat(
    val extension: String,
    val mimeType: String,
    val label: String,
) {
    PDF("pdf", "application/pdf", "PDF"),
    PNG("png", "image/png", "Imagen PNG"),
}

data class GeneratedReport(
    val file: File,
    val format: ReportFormat,
    val name: String,
    val sizeBytes: Long,
    val modifiedAtMillis: Long,
)
