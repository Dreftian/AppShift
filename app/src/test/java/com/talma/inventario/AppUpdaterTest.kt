package com.talma.inventario

import com.talma.inventario.data.backup.DataBackupManager
import com.talma.inventario.domain.model.Airline
import com.talma.inventario.domain.model.ContainerCondition
import com.talma.inventario.domain.model.ContainerItem
import com.talma.inventario.domain.model.FlightType
import com.talma.inventario.domain.model.Inventory
import com.talma.inventario.update.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppUpdaterTest {

    @Test
    fun isNewerVersion_detectsUpgradeProperly() {
        assertTrue(AppUpdater.isNewerVersion("1.0.1", "1.0.0"))
        assertTrue(AppUpdater.isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(AppUpdater.isNewerVersion("2.0.0", "1.9.9"))
        assertTrue(AppUpdater.isNewerVersion("1.2", "1.1.9"))
    }

    @Test
    fun isNewerVersion_rejectsSameOrOlderVersions() {
        assertFalse(AppUpdater.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("0.9.9", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0-beta", "1.0.0"))
    }

    @Test
    fun parseSha256Digest_handlesValidAndInvalid() {
        val hex = "9e07fe6a78e5a2cde763b65c523696f001dd69dc255012b298e5703850451b0e"
        assertEquals(hex, AppUpdater.parseSha256Digest("sha256:$hex"))
        assertEquals(hex, AppUpdater.parseSha256Digest("SHA256:${hex.uppercase()}"))
        assertNull(AppUpdater.parseSha256Digest("sha256:short"))
        assertNull(AppUpdater.parseSha256Digest(""))
    }

    @Test
    fun computeFileSha256_matchesKnownHash() {
        val tmp = File.createTempFile("appshift_hash", ".txt")
        try {
            tmp.writeText("hello", Charsets.UTF_8)
            assertEquals(
                "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
                AppUpdater.computeFileSha256(tmp),
            )
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun shouldRunSilentCheck_respects24hInterval() {
        val now = 100_000_000L
        assertTrue(AppUpdater.shouldRunSilentCheck(0L, now))
        assertFalse(AppUpdater.shouldRunSilentCheck(now - 3600_000L, now))
        assertTrue(AppUpdater.shouldRunSilentCheck(now - AppUpdater.SILENT_CHECK_INTERVAL_MS, now))
    }

    @Test
    fun csvExport_includesBomAndEscapesQuotes() {
        val inv = Inventory(
            id = "inv-1",
            airline = Airline.AIR_FRANCE,
            dateTimeMillis = 1766664000000L,
            containers = listOf(
                ContainerItem(
                    id = "c-1",
                    inventoryId = "inv-1",
                    flightType = FlightType.LLEGADA,
                    code = "AKE13975AF",
                    condition = ContainerCondition.MAL_ESTADO,
                    observation = "Abolladura, puerta \"B\"",
                )
            ),
        )
        val csv = DataBackupManager.encodeInventoriesToCsv(listOf(inv))
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("AKE13975AF"))
        assertTrue(csv.contains("\"Abolladura, puerta \"\"B\"\"\""))
    }
}
