package com.talma.inventario.domain.model

enum class FlightType(val shortLabel: String, val fullLabel: String) {
    LLEGADA("Vlo. Llegada", "Vuelo de Llegada"),
    SALIDA("Vlo. Salida", "Vuelo de Salida");

    companion object {
        fun fromStored(value: String?): FlightType =
            entries.firstOrNull { it.name == value || it.shortLabel == value } ?: LLEGADA
    }
}
