package sd.potato.ews.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.domain.model.SyncHttpOutcome
import sd.potato.ews.fieldapp.domain.model.SyncPolicy
import sd.potato.ews.fieldapp.domain.model.SyncQueueFilterMode
import sd.potato.ews.fieldapp.domain.model.SyncQueueFilters
import sd.potato.ews.fieldapp.domain.model.SyncQueueItem
import sd.potato.ews.fieldapp.domain.model.SyncStatus

class SyncPolicyTest {

    @Test
    fun validateServerBaseUrl_allowsEmptyAndHttpsAndLocalhostDev() {
        assertNull(SyncPolicy.validateServerBaseUrl(""))
        assertNull(SyncPolicy.validateServerBaseUrl("   "))
        assertNull(SyncPolicy.validateServerBaseUrl("https://api.example.org"))
        assertNull(SyncPolicy.validateServerBaseUrl("https://api.example.org/v1"))
        assertNull(SyncPolicy.validateServerBaseUrl("http://localhost:8080"))
        assertNull(SyncPolicy.validateServerBaseUrl("http://127.0.0.1:8080"))
        assertNull(SyncPolicy.validateServerBaseUrl("http://10.0.2.2:8080"))
    }

    @Test
    fun validateServerBaseUrl_rejectsInsecureRemoteHttpAndSpaces() {
        assertNotNull(SyncPolicy.validateServerBaseUrl("http://api.example.org"))
        assertNotNull(SyncPolicy.validateServerBaseUrl("ftp://api.example.org"))
        assertNotNull(SyncPolicy.validateServerBaseUrl("https://api.example.org/my server"))
    }

    @Test
    fun classifyHttpStatus_mapsConflict409ToConflictNeverOverwrite() {
        val outcome = SyncPolicy.classifyHttpStatus(409)
        assertTrue(outcome is SyncHttpOutcome.Conflict)

        val outcomeWithMessage = SyncPolicy.classifyHttpStatus(409, "نسخة أحدث على الخادم")
        assertTrue(outcomeWithMessage is SyncHttpOutcome.Conflict)
        assertEquals(
            "نسخة أحدث على الخادم",
            (outcomeWithMessage as SyncHttpOutcome.Conflict).arabicMessage
        )
    }

    @Test
    fun classifyHttpStatus_mapsSuccessRetryableAndPermanentErrors() {
        assertTrue(SyncPolicy.classifyHttpStatus(200) is SyncHttpOutcome.Success)
        assertTrue(SyncPolicy.classifyHttpStatus(201) is SyncHttpOutcome.Success)
        assertTrue(SyncPolicy.classifyHttpStatus(408) is SyncHttpOutcome.RetryableError)
        assertTrue(SyncPolicy.classifyHttpStatus(429) is SyncHttpOutcome.RetryableError)
        assertTrue(SyncPolicy.classifyHttpStatus(500) is SyncHttpOutcome.RetryableError)
        assertTrue(SyncPolicy.classifyHttpStatus(503) is SyncHttpOutcome.RetryableError)
        assertTrue(SyncPolicy.classifyHttpStatus(400) is SyncHttpOutcome.PermanentError)
        assertTrue(SyncPolicy.classifyHttpStatus(401) is SyncHttpOutcome.PermanentError)
        assertTrue(SyncPolicy.classifyHttpStatus(403) is SyncHttpOutcome.PermanentError)
        assertTrue(SyncPolicy.classifyHttpStatus(404) is SyncHttpOutcome.PermanentError)
    }

    @Test
    fun shouldAutoRetry_neverRetriesConflictOrUploadedOrExhaustedItems() {
        assertFalse(SyncPolicy.shouldAutoRetry(SyncStatus.CONFLICT, 0))
        assertFalse(SyncPolicy.shouldAutoRetry(SyncStatus.UPLOADED, 0))
        assertTrue(SyncPolicy.shouldAutoRetry(SyncStatus.PENDING_UPLOAD, 0))
        assertTrue(SyncPolicy.shouldAutoRetry(SyncStatus.FAILED, SyncPolicy.MAX_AUTO_RETRIES - 1))
        assertFalse(SyncPolicy.shouldAutoRetry(SyncStatus.FAILED, SyncPolicy.MAX_AUTO_RETRIES))
    }

    @Test
    fun computeBackoffMinutes_growsExponentiallyAndCapsAtSixty() {
        assertEquals(1L, SyncPolicy.computeBackoffMinutes(-1))
        assertEquals(1L, SyncPolicy.computeBackoffMinutes(0))
        assertEquals(2L, SyncPolicy.computeBackoffMinutes(1))
        assertEquals(4L, SyncPolicy.computeBackoffMinutes(2))
        assertEquals(8L, SyncPolicy.computeBackoffMinutes(3))
        assertEquals(16L, SyncPolicy.computeBackoffMinutes(4))
        assertEquals(32L, SyncPolicy.computeBackoffMinutes(5))
        assertEquals(60L, SyncPolicy.computeBackoffMinutes(6))
        assertEquals(60L, SyncPolicy.computeBackoffMinutes(12))
    }

    @Test
    fun syncQueueFilters_separatesPendingFailedConflictAndUploaded() {
        fun item(id: String, status: SyncStatus) = SyncQueueItem(
            queueId = id,
            entityType = "VISIT",
            entityId = "e-$id",
            operation = "CREATE",
            syncStatus = status,
            retryCount = 0,
            lastError = null,
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 1000L
        )
        val queue = listOf(
            item("q1", SyncStatus.PENDING_UPLOAD),
            item("q2", SyncStatus.UPLOADING),
            item("q3", SyncStatus.FAILED),
            item("q4", SyncStatus.CONFLICT),
            item("q5", SyncStatus.UPLOADED)
        )
        assertEquals(5, SyncQueueFilters.filter(queue, SyncQueueFilterMode.ALL).size)
        assertEquals(listOf("q1", "q2"), SyncQueueFilters.filter(queue, SyncQueueFilterMode.PENDING).map { it.queueId })
        assertEquals(listOf("q3"), SyncQueueFilters.filter(queue, SyncQueueFilterMode.FAILED).map { it.queueId })
        assertEquals(listOf("q4"), SyncQueueFilters.filter(queue, SyncQueueFilterMode.CONFLICT).map { it.queueId })
        assertEquals(listOf("q5"), SyncQueueFilters.filter(queue, SyncQueueFilterMode.UPLOADED).map { it.queueId })
    }
}
