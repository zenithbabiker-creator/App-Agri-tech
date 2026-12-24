package sd.potato.ews.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.domain.model.PhotoSlotType
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.VisitRules

class VisitRulesTest {

    @Test
    fun `exactly six standardized photo slots are defined`() {
        assertEquals(6, VisitRules.MAX_PHOTOS_PER_VISIT)
        assertEquals(6, PhotoSlotType.entries.size)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), PhotoSlotType.entries.map { it.slotOrder })
    }

    @Test
    fun `canDeleteLocalPhoto blocks deletion after upload begins or completes`() {
        assertTrue(VisitRules.canDeleteLocalPhoto(SyncStatus.LOCAL_ONLY, null))
        assertTrue(VisitRules.canDeleteLocalPhoto(SyncStatus.PENDING_UPLOAD, null))
        assertTrue(VisitRules.canDeleteLocalPhoto(SyncStatus.FAILED, null))

        assertFalse(VisitRules.canDeleteLocalPhoto(SyncStatus.UPLOADING, null))
        assertFalse(VisitRules.canDeleteLocalPhoto(SyncStatus.UPLOADED, "s3://bucket/photo.jpg"))
        assertFalse(VisitRules.canDeleteLocalPhoto(SyncStatus.PENDING_UPLOAD, "s3://bucket/photo.jpg"))
    }

    @Test
    fun `validateVisitDates prevents symptom onset date after visit date`() {
        val visitDay = 1_735_000_000_000L
        val threeDaysEarlier = visitDay - (3 * 86_400_000L)
        val threeDaysLater = visitDay + (3 * 86_400_000L)

        assertNull(VisitRules.validateVisitDates(visitDay, null))
        assertNull(VisitRules.validateVisitDates(visitDay, threeDaysEarlier))
        assertNull(VisitRules.validateVisitDates(visitDay, visitDay))
        assertNotNull(VisitRules.validateVisitDates(visitDay, threeDaysLater))
    }
}
