package sd.potato.ews.fieldapp.core.id

import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.UUID

/**
 * Generates immutable, globally unique identifiers locally without internet access.
 *
 * Rules enforced from specification:
 * - Never uses IMEI, MAC address, or IP address.
 * - Farm IDs use RFC 9562 UUID v7 (time-ordered prefix + 74 bits CSPRNG entropy)
 *   for PostgreSQL B-tree locality while keeping explicit timestamps separate.
 * - Installation IDs use UUID v4 and remain strictly separate from Farm IDs.
 */
object UuidGenerator {

    private val secureRandom = SecureRandom()

    fun generateUuidV7(epochMillis: Long = System.currentTimeMillis()): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)

        // 48-bit big-endian Unix timestamp in milliseconds
        bytes[0] = ((epochMillis ushr 40) and 0xFF).toByte()
        bytes[1] = ((epochMillis ushr 32) and 0xFF).toByte()
        bytes[2] = ((epochMillis ushr 24) and 0xFF).toByte()
        bytes[3] = ((epochMillis ushr 16) and 0xFF).toByte()
        bytes[4] = ((epochMillis ushr 8) and 0xFF).toByte()
        bytes[5] = (epochMillis and 0xFF).toByte()

        // Version 7 (0111xxxx)
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x70).toByte()

        // Variant RFC 4122 / 9562 (10xxxxxx)
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()

        val buffer = ByteBuffer.wrap(bytes)
        val high = buffer.getLong()
        val low = buffer.getLong()
        return UUID(high, low).toString()
    }

    fun generateUuidV4(): String = UUID.randomUUID().toString()

    /**
     * Derives a short, human-readable display code from the Farm UUID for field usability.
     * The UUID remains the sole primary identifier across devices and backend synchronization.
     */
    fun deriveShortFarmCode(farmUuid: String): String {
        val compact = farmUuid.replace("-", "").uppercase()
        if (compact.length < 12) return "SD-UNKNOWN"
        val partA = compact.substring(compact.length - 8, compact.length - 4)
        val partB = compact.substring(compact.length - 4)
        return "SD-$partA-$partB"
    }
}
