package com.talma.inventario.domain.model

enum class Airline(val displayName: String, val iataCode: String, val accentColorHex: Long) {
    AIR_CANADA("AIR CANADA", "AC", 0xFFE31837),
    KLM("KLM", "KL", 0xFF00A1DE),
    AIR_FRANCE("AIR FRANCE", "AF", 0xFF002157),
    DELTA_AIRLINES("DELTA AIRLINES", "DL", 0xFFC8102E);

    companion object {
        fun fromNameOrNull(value: String?): Airline? {
            if (value.isNullOrBlank()) return null
            val norm = value.trim().uppercase()
            return entries.firstOrNull {
                it.name == norm || it.displayName == norm || it.iataCode == norm
            }
        }

        fun fromNameOrDefault(value: String?): Airline = fromNameOrNull(value) ?: AIR_FRANCE
    }
}
