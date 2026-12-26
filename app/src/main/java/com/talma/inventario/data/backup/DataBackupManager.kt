package com.talma.inventario.data.backup

import com.talma.inventario.domain.model.Airline
import com.talma.inventario.domain.model.ContainerCondition
import com.talma.inventario.domain.model.ContainerItem
import com.talma.inventario.domain.model.FlightType
import com.talma.inventario.domain.model.Inventory
import com.talma.inventario.domain.util.DateTimeUtils
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object DataBackupManager {

    private const val FORMAT_VERSION = 1

    fun encodeInventoriesToJson(inventories: List<Inventory>): String {
        val root = JSONObject()
        root.put("app", "AppShift")
        root.put("formatVersion", FORMAT_VERSION)
        root.put("exportedAtMillis", System.currentTimeMillis())
        val array = JSONArray()
        for (inv in inventories) {
            val invJson = JSONObject()
            invJson.put("id", inv.id)
            invJson.put("airline", inv.airline.name)
            invJson.put("dateTimeMillis", inv.dateTimeMillis)
            invJson.put("notes", inv.notes)
            invJson.put("updatedAtMillis", inv.updatedAtMillis)
            val cArr = JSONArray()
            for (c in inv.containers) {
                val cj = JSONObject()
                cj.put("id", c.id)
                cj.put("flightType", c.flightType.name)
                cj.put("code", c.code)
                cj.put("condition", c.condition.name)
                cj.put("observation", c.observation)
                cj.put("recordedAtMillis", c.recordedAtMillis)
                cArr.put(cj)
            }
            invJson.put("containers", cArr)
            array.put(invJson)
        }
        root.put("inventories", array)
        return root.toString(2)
    }

    fun decodeInventoriesFromJson(jsonText: String): List<Inventory> {
        val root = JSONObject(jsonText)
        val array = root.optJSONArray("inventories") ?: return emptyList()
        val result = mutableListOf<Inventory>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
            val airline = Airline.fromNameOrDefault(obj.optString("airline", ""))
            val dateTime = obj.optLong("dateTimeMillis", System.currentTimeMillis())
            val notes = obj.optString("notes", "")
            val updatedAt = obj.optLong("updatedAtMillis", dateTime)
            val cArr = obj.optJSONArray("containers") ?: JSONArray()
            val containers = mutableListOf<ContainerItem>()
            for (j in 0 until cArr.length()) {
                val co = cArr.optJSONObject(j) ?: continue
                val code = co.optString("code", "").trim()
                if (code.isBlank()) continue
                containers += ContainerItem(
                    id = co.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                    inventoryId = id,
                    flightType = FlightType.fromStored(co.optString("flightType", "")),
                    code = code.uppercase(),
                    condition = ContainerCondition.fromStored(co.optString("condition", "")),
                    photoPath = null,
                    observation = co.optString("observation", ""),
                    recordedAtMillis = co.optLong("recordedAtMillis", dateTime),
                )
            }
            result += Inventory(
                id = id,
                airline = airline,
                dateTimeMillis = dateTime,
                notes = notes,
                containers = containers,
                updatedAtMillis = updatedAt,
            )
        }
        return result
    }

    /** Excel-friendly UTF-8 with BOM CSV export. */
    fun encodeInventoriesToCsv(inventories: List<Inventory>): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("FECHA_INVENTARIO,AEROLINEA,TIPO_VUELO,CODIGO,ESTADO,OBSERVACION,TIENE_FOTO,FECHA_REGISTRO")
        for (inv in inventories) {
            val invDate = DateTimeUtils.formatDateTime(inv.dateTimeMillis)
            if (inv.containers.isEmpty()) {
                sb.appendLine(
                    listOf(invDate, inv.airline.displayName, "", "", "", inv.notes, "NO", "")
                        .joinToString(",") { csvEscape(it) },
                )
            } else {
                for (c in inv.containers) {
                    sb.appendLine(
                        listOf(
                            invDate,
                            inv.airline.displayName,
                            c.flightType.shortLabel,
                            c.code,
                            c.condition.label,
                            c.observation,
                            if (!c.photoPath.isNullOrBlank()) "SI" else "NO",
                            DateTimeUtils.formatDateTime(c.recordedAtMillis),
                        ).joinToString(",") { csvEscape(it) },
                    )
                }
            }
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
