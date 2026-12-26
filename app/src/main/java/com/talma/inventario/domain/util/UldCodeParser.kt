package com.talma.inventario.domain.util

import com.talma.inventario.domain.model.Airline
import java.util.Locale

object UldCodeParser {
    val commonPrefixes: List<String> = listOf("AKE", "AKY", "AKX", "DPE", "PMC", "PAG")

    private val nonAlphanumericRegex = Regex("[^A-Z0-9]")
    private val formattingRegex = Regex("[\\s\\-_.]+")
    private val strictUldRegex = Regex("^[A-Z]{3}\\d{4,5}[A-Z0-9]{2}$")
    private val candidateRegex = Regex(
        "(?<![A-Z0-9])([A-Z]{3})[\\s\\-_.]*([0-9OQIL]{4,5})[\\s\\-_.]*([A-Z0-9]{2})(?![A-Z0-9])",
    )
    private val ocrPrefixShapeRegex = Regex("^([A-Z]{3})([0-9OQIL]{4,5})([A-Z0-9]{2})$")

    fun normalize(raw: String): String {
        val cleaned = raw
            .trim()
            .uppercase(Locale.ROOT)
            .replace(nonAlphanumericRegex, "")

        val shapeMatch = ocrPrefixShapeRegex.matchEntire(cleaned) ?: return cleaned
        val prefix = shapeMatch.groupValues[1]
        val rawDigits = shapeMatch.groupValues[2]
        val suffix = shapeMatch.groupValues[3]

        val hasLetterInSuffix = suffix.any { it.isLetter() }
        val realDigitCount = rawDigits.count { it.isDigit() }
        if (!hasLetterInSuffix || realDigitCount < 3) {
            return cleaned
        }

        val repairedDigits = repairDigits(rawDigits)
        return "$prefix$repairedDigits$suffix"
    }

    fun extractCandidates(text: String): List<String> {
        if (text.isBlank()) return emptyList()

        val upper = text.uppercase(Locale.ROOT)
        val ranked = LinkedHashMap<String, CandidateScore>()
        var order = 0

        for (match in candidateRegex.findAll(upper)) {
            val prefix = match.groupValues[1]
            val rawDigits = match.groupValues[2]
            val suffix = match.groupValues[3]

            val hasLetterInSuffix = suffix.any { it.isLetter() }
            val realDigitCount = rawDigits.count { it.isDigit() }
            if (!hasLetterInSuffix || realDigitCount < 3) continue

            val repairedDigits = repairDigits(rawDigits)
            val candidate = "$prefix$repairedDigits$suffix"
            if (!strictUldRegex.matches(candidate)) continue

            if (!ranked.containsKey(candidate)) {
                val score = (if (prefix in commonPrefixes) 2 else 0) +
                    (if (suggestAirlineFromCode(candidate) != null) 2 else 0) +
                    (if (repairedDigits.length == 5) 1 else 0)
                ranked[candidate] = CandidateScore(score = score, order = order++)
            }
        }

        return ranked.entries
            .sortedWith(compareByDescending<Map.Entry<String, CandidateScore>> { it.value.score }.thenBy { it.value.order })
            .map { it.key }
    }

    fun isValidUldCode(code: String): Boolean {
        val compact = code
            .trim()
            .uppercase(Locale.ROOT)
            .replace(formattingRegex, "")
        return strictUldRegex.matches(compact)
    }

    fun suggestAirlineFromCode(code: String): Airline? {
        val normalized = normalize(code)
        if (!isValidUldCode(normalized)) return null
        return when (normalized.takeLast(2)) {
            "R7", "AC" -> Airline.AIR_CANADA
            "KL" -> Airline.KLM
            "AF" -> Airline.AIR_FRANCE
            "DL" -> Airline.DELTA_AIRLINES
            else -> null
        }
    }

    private fun repairDigits(rawDigits: String): String = buildString(rawDigits.length) {
        for (ch in rawDigits) {
            append(
                when (ch) {
                    'O', 'Q' -> '0'
                    'I', 'L' -> '1'
                    else -> ch
                }
            )
        }
    }

    private data class CandidateScore(val score: Int, val order: Int)
}
