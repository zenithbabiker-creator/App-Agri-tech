package sd.potato.ews.fieldapp.core.util

/**
 * Pure Kotlin helper converting Arabic-Indic (`٠`–`٩`) and Extended Arabic-Indic (`۰`–`۹`)
 * digits plus Arabic/comma decimal separators into standard ASCII decimals.
 *
 * Ensures Field Representatives typing coordinates, area, dosage, or costs on Arabic
 * Android keyboards are never blocked by locale-specific digit glyphs.
 */
object NumericInputNormalizer {

    fun normalizeDecimal(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder(trimmed.length)
        for (ch in trimmed) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                '٫', ',' -> sb.append('.')
                '−', '–' -> sb.append('-')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseDoubleOrNull(raw: String): Double? {
        val normalized = normalizeDecimal(raw)
        return if (normalized.isEmpty()) null else normalized.toDoubleOrNull()
    }

    fun parseFloatOrNull(raw: String): Float? {
        val normalized = normalizeDecimal(raw)
        return if (normalized.isEmpty()) null else normalized.toFloatOrNull()
    }
}
