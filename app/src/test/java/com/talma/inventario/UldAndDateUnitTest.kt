package com.talma.inventario

import com.talma.inventario.domain.model.Airline
import com.talma.inventario.domain.util.DateTimeUtils
import com.talma.inventario.domain.util.UldCodeParser
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UldAndDateUnitTest {

    @Test
    fun normalize_trimsUppercasesAndRemovesPunctuation() {
        assertEquals("AKE13975AF", UldCodeParser.normalize("  ake-13975 af  "))
        assertEquals("DPE89773R7", UldCodeParser.normalize("dpe_89773.r7"))
        assertEquals("AKY17302DL", UldCodeParser.normalize("  aky 17302-dl\n"))
    }

    @Test
    fun normalize_repairsCommonOcrDigitsPrudently() {
        assertEquals("AKE13075AF", UldCodeParser.normalize("AKE 13O75 AF"))
        assertEquals("DPE12345R7", UldCodeParser.normalize("dpe I2345 r7"))
        assertEquals("HOLAMUNDO", UldCodeParser.normalize("hola mundo"))
    }

    @Test
    fun extractCandidates_findsCodesInNoisyOcrText() {
        val noisy = """
            TALMA SERVICIOS AEROPORTUARIOS
            ULD: AKE 13975 AF   TARE 75KG
            PALLET -> PMC-12345-AC
            SECUNDARIO: DPE89773R7 / AKY17302DL
            REF: 9988776655   BOX 123456
            REPETIDO AKE-13975 AF
        """.trimIndent()

        val candidates = UldCodeParser.extractCandidates(noisy)
        assertTrue(candidates.contains("AKE13975AF"))
        assertTrue(candidates.contains("PMC12345AC"))
        assertTrue(candidates.contains("DPE89773R7"))
        assertTrue(candidates.contains("AKY17302DL"))
        assertEquals(candidates.size, candidates.distinct().size)
        assertFalse(candidates.any { it.startsWith("BOX") })
    }

    @Test
    fun extractCandidates_repairsSingleOcrConfusionAndHandles4Digits() {
        val text = "INSPECCION AKE 13O75 AF Y AKE 9670 KL"
        val candidates = UldCodeParser.extractCandidates(text)
        assertEquals(listOf("AKE13075AF", "AKE9670KL"), candidates)
    }

    @Test
    fun isValidUldCode_validatesFormat() {
        assertTrue(UldCodeParser.isValidUldCode("AKE13975AF"))
        assertTrue(UldCodeParser.isValidUldCode("AKY17302DL"))
        assertTrue(UldCodeParser.isValidUldCode("AKE96705KL"))
        assertTrue(UldCodeParser.isValidUldCode("DPE89773R7"))
        assertTrue(UldCodeParser.isValidUldCode("PMC1234AC"))
        assertTrue(UldCodeParser.isValidUldCode("ake 13975-af"))

        assertFalse(UldCodeParser.isValidUldCode(""))
        assertFalse(UldCodeParser.isValidUldCode("AK13975AF"))
        assertFalse(UldCodeParser.isValidUldCode("AKE123AF"))
        assertFalse(UldCodeParser.isValidUldCode("AKE123456AF"))
        assertFalse(UldCodeParser.isValidUldCode("AKE13O75AF"))
    }

    @Test
    fun suggestAirlineFromCode_mapsKnownSuffixes() {
        assertEquals(Airline.AIR_CANADA, UldCodeParser.suggestAirlineFromCode("DPE89773R7"))
        assertEquals(Airline.AIR_CANADA, UldCodeParser.suggestAirlineFromCode("PMC12345AC"))
        assertEquals(Airline.KLM, UldCodeParser.suggestAirlineFromCode("AKE96705KL"))
        assertEquals(Airline.AIR_FRANCE, UldCodeParser.suggestAirlineFromCode("AKE13975AF"))
        assertEquals(Airline.DELTA_AIRLINES, UldCodeParser.suggestAirlineFromCode("AKY17302DL"))
        assertNull(UldCodeParser.suggestAirlineFromCode("AKE12345IB"))
        assertNull(UldCodeParser.suggestAirlineFromCode("INVALID"))
    }

    @Test
    fun commonPrefixes_containsExpectedPrefixes() {
        assertEquals(
            listOf("AKE", "AKY", "AKX", "DPE", "PMC", "PAG"),
            UldCodeParser.commonPrefixes,
        )
    }

    @Test
    fun dateTimeUtils_formatsValuesCorrectly() {
        val zone = ZoneId.systemDefault()
        val millis = LocalDateTime.of(2026, 12, 25, 14, 5, 9)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        assertEquals("25/12/2026 14:05:09", DateTimeUtils.formatDateTime(millis))
        assertEquals("25/12/2026, 02:05 PM", DateTimeUtils.formatDateTimeShort(millis))
        assertEquals("25/12/2026", DateTimeUtils.formatDateOnly(millis))
        assertEquals("14:05", DateTimeUtils.formatTime24(millis))
        assertEquals("20261225_140509", DateTimeUtils.formatFileTimestamp(millis))
    }

    @Test
    fun dateTimeUtils_combineAndUtcStartOfDayPreserveLocalDate() {
        val dateUtcMillis = LocalDate.of(2026, 12, 25)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val combined = DateTimeUtils.combineDateAndTime(dateUtcMillis, hour = 7, minute = 21, second = 30)
        val parts = DateTimeUtils.extractLocalParts(combined)

        assertEquals(LocalDate.of(2026, 12, 25), parts.toLocalDate())
        assertEquals(LocalTime.of(7, 21, 30), parts.toLocalTime())
        assertEquals(dateUtcMillis, DateTimeUtils.utcStartOfDayMillis(combined))
    }
}
