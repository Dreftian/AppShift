package com.talma.inventario.domain.util

import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeUtils {
    private val pdfDateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.US)

    private val shortDateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy, hh:mm a", Locale.US)

    private val dateOnlyFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US)

    private val time24Formatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    private val fileTimestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US)

    fun nowMillis(): Long = System.currentTimeMillis()

    fun formatDateTime(millis: Long): String =
        extractLocalParts(millis).format(pdfDateTimeFormatter)

    fun formatDateTimeShort(millis: Long): String =
        extractLocalParts(millis).format(shortDateTimeFormatter)

    fun formatDateOnly(millis: Long): String =
        extractLocalParts(millis).format(dateOnlyFormatter)

    fun formatTime24(millis: Long): String =
        extractLocalParts(millis).format(time24Formatter)

    fun formatFileTimestamp(millis: Long): String =
        extractLocalParts(millis).format(fileTimestampFormatter)

    fun combineDateAndTime(
        dateMillisUtc: Long,
        hour: Int,
        minute: Int,
        second: Int = 0,
    ): Long {
        val utcDate = Instant.ofEpochMilli(dateMillisUtc)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
        val localTime = LocalTime.of(
            hour.coerceIn(0, 23),
            minute.coerceIn(0, 59),
            second.coerceIn(0, 59),
        )
        return LocalDateTime.of(utcDate, localTime)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }

    fun extractLocalParts(millis: Long): LocalDateTime =
        Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .toLocalDateTime()

    fun utcStartOfDayMillis(millis: Long): Long {
        val localDate = extractLocalParts(millis).toLocalDate()
        return localDate.atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    }
}
