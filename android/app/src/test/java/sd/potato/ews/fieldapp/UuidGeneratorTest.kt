package sd.potato.ews.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.core.id.UuidGenerator
import java.util.UUID

class UuidGeneratorTest {

    @Test
    fun `generateUuidV7 produces valid RFC 9562 version 7 variant 2 UUID`() {
        val id = UuidGenerator.generateUuidV7(1_730_000_000_000L)
        val parsed = UUID.fromString(id)
        assertEquals(7, parsed.version())
        assertEquals(2, parsed.variant())
    }

    @Test
    fun `generateUuidV7 creates unique IDs across consecutive calls`() {
        val ids = (1..200).map { UuidGenerator.generateUuidV7() }.toSet()
        assertEquals(200, ids.size)
    }

    @Test
    fun `deriveShortFarmCode is deterministic and separate from installation ID`() {
        val farmId = UuidGenerator.generateUuidV7()
        val installationId = UuidGenerator.generateUuidV4()
        assertNotEquals(farmId, installationId)

        val short1 = UuidGenerator.deriveShortFarmCode(farmId)
        val short2 = UuidGenerator.deriveShortFarmCode(farmId)
        assertEquals(short1, short2)
        assertTrue(short1.startsWith("SD-"))
    }
}
