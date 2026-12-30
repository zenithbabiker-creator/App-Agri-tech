package sd.potato.ews.fieldapp

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.domain.model.BulkRetryResult
import sd.potato.ews.fieldapp.domain.model.LinkedEntityUpdateCounts
import sd.potato.ews.fieldapp.domain.model.LinkedEntityUpdateOutcome
import sd.potato.ews.fieldapp.domain.model.RetryQueueItemResult
import sd.potato.ews.fieldapp.domain.model.SyncPolicy
import sd.potato.ews.fieldapp.domain.model.SyncQueueFilterMode
import sd.potato.ews.fieldapp.domain.model.SyncQueueFilters
import sd.potato.ews.fieldapp.domain.model.SyncQueueItem
import sd.potato.ews.fieldapp.domain.model.SyncQueueSummary
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.VisitRules
import sd.potato.ews.fieldapp.domain.model.runCatchingPreservingCancellation

/**
 * Pure JVM unit tests for R1 — Queue Integrity policy rules.
 *
 * NOTE: Room SQL/DAO execution tests (including 60 exhausted FAILED + 5 PENDING_UPLOAD
 * and media upload_status guards) require either Robolectric or an Android instrumented
 * test runner with JDK 17 / Gradle 8.9 / Android SDK 35.
 */
class QueueIntegrityR1Test {

    @Test
    fun retryBoundary_fourIsRetryableAndFiveIsPermanentlyFailed() {
        assertTrue(SyncPolicy.isRetryableFailure(SyncStatus.FAILED, 4))
        assertFalse(SyncPolicy.isPermanentlyFailed(SyncStatus.FAILED, 4))
        assertTrue(SyncPolicy.shouldAutoRetry(SyncStatus.FAILED, 4))
        assertFalse(SyncPolicy.requiresManualConfirmationBeforeRetry(SyncStatus.FAILED, 4))

        assertFalse(SyncPolicy.isRetryableFailure(SyncStatus.FAILED, SyncPolicy.MAX_AUTO_RETRIES))
        assertTrue(SyncPolicy.isPermanentlyFailed(SyncStatus.FAILED, SyncPolicy.MAX_AUTO_RETRIES))
        assertFalse(SyncPolicy.shouldAutoRetry(SyncStatus.FAILED, SyncPolicy.MAX_AUTO_RETRIES))
        assertTrue(
            SyncPolicy.requiresManualConfirmationBeforeRetry(
                SyncStatus.FAILED,
                SyncPolicy.MAX_AUTO_RETRIES
            )
        )
    }

    @Test
    fun requiresManualConfirmation_coversConflictAndExhaustedFailureOnly() {
        assertTrue(SyncPolicy.requiresManualConfirmationBeforeRetry(SyncStatus.CONFLICT, 0))
        assertTrue(SyncPolicy.requiresManualConfirmationBeforeRetry(SyncStatus.FAILED, 5))
        assertTrue(SyncPolicy.requiresManualConfirmationBeforeRetry(SyncStatus.FAILED, 7))
        assertFalse(SyncPolicy.requiresManualConfirmationBeforeRetry(SyncStatus.FAILED, 0))
        assertFalse(SyncPolicy.requiresManualConfirmationBeforeRetry(SyncStatus.PENDING_UPLOAD, 0))
    }

    @Test
    fun shouldScheduleAutoRetry_isFalseWhenOnlyPermanentFailuresOccurred() {
        assertFalse(SyncPolicy.shouldScheduleAutoRetry(failedCount = 0, permanentFailedCount = 0))
        assertFalse(SyncPolicy.shouldScheduleAutoRetry(failedCount = 3, permanentFailedCount = 3))
        assertTrue(SyncPolicy.shouldScheduleAutoRetry(failedCount = 3, permanentFailedCount = 2))
        assertTrue(SyncPolicy.shouldScheduleAutoRetry(failedCount = 1, permanentFailedCount = 0))
    }

    @Test
    fun syncQueueSummary_separatesSixtyPermanentFailuresFromPendingAndRetryable() {
        val exhaustedOnly = SyncQueueSummary(
            pendingCount = 5,
            failedCount = 60,
            permanentlyFailedCount = 60
        )
        assertEquals(0, exhaustedOnly.retryableFailedCount)
        assertEquals(5, exhaustedOnly.totalActionable)

        val mixed = SyncQueueSummary(
            pendingCount = 5,
            failedCount = 63,
            permanentlyFailedCount = 60
        )
        assertEquals(3, mixed.retryableFailedCount)
        assertEquals(8, mixed.totalActionable)
    }

    /**
     * Verifies the domain result contract only; Room/repository execution remains blocked
     * without JDK/Gradle/SDK/Robolectric.
     */
    @Test
    fun retryQueueItemResult_distinguishesRequeuedOutcomesAndRejections() {
        val outcomes = listOf(
            RetryQueueItemResult.Requeued(LinkedEntityUpdateOutcome.UPDATED),
            RetryQueueItemResult.Requeued(LinkedEntityUpdateOutcome.GUARDED_PROTECTED),
            RetryQueueItemResult.Requeued(LinkedEntityUpdateOutcome.MISSING),
            RetryQueueItemResult.Requeued(LinkedEntityUpdateOutcome.UNVERIFIED_NON_MEDIA),
            RetryQueueItemResult.NotFound,
            RetryQueueItemResult.NotEligible,
            RetryQueueItemResult.ConfirmationRequired,
            RetryQueueItemResult.ConcurrentModification
        )
        assertEquals(8, outcomes.toSet().size)
        assertEquals(
            LinkedEntityUpdateOutcome.UPDATED,
            (outcomes[0] as RetryQueueItemResult.Requeued).linkedEntityUpdate
        )
        assertEquals(
            LinkedEntityUpdateOutcome.GUARDED_PROTECTED,
            (outcomes[1] as RetryQueueItemResult.Requeued).linkedEntityUpdate
        )
        assertEquals(
            LinkedEntityUpdateOutcome.MISSING,
            (outcomes[2] as RetryQueueItemResult.Requeued).linkedEntityUpdate
        )
        assertEquals(
            LinkedEntityUpdateOutcome.UNVERIFIED_NON_MEDIA,
            (outcomes[3] as RetryQueueItemResult.Requeued).linkedEntityUpdate
        )
        assertFalse(outcomes[4] is RetryQueueItemResult.Requeued)
        assertFalse(outcomes[5] is RetryQueueItemResult.Requeued)
        assertFalse(outcomes[6] is RetryQueueItemResult.Requeued)
        assertFalse(outcomes[7] is RetryQueueItemResult.Requeued)
    }

    @Test
    fun runCatchingPreservingCancellation_rethrowsCancellationAndCapturesRegularFailures() = runTest {
        var rethrown = false
        try {
            runCatchingPreservingCancellation<Int> {
                throw CancellationException("coroutine cancelled")
            }
        } catch (_: CancellationException) {
            rethrown = true
        }
        assertTrue(rethrown)

        val failureResult = runCatchingPreservingCancellation<Int> {
            throw IllegalStateException("db failed")
        }
        assertTrue(failureResult.isFailure)
        assertTrue(failureResult.exceptionOrNull() is IllegalStateException)

        val successResult = runCatchingPreservingCancellation { 42 }
        assertEquals(Result.success(42), successResult)
    }

    @Test
    fun classifyMediaStatusUpdateResult_separatesUpdatedGuardedAndMissingRows() {
        assertEquals(
            LinkedEntityUpdateOutcome.UPDATED,
            SyncPolicy.classifyMediaStatusUpdateResult(affectedRows = 1, recordExistsAfterAttempt = true)
        )
        assertEquals(
            LinkedEntityUpdateOutcome.UPDATED,
            SyncPolicy.classifyMediaStatusUpdateResult(affectedRows = 1, recordExistsAfterAttempt = false)
        )
        assertEquals(
            LinkedEntityUpdateOutcome.GUARDED_PROTECTED,
            SyncPolicy.classifyMediaStatusUpdateResult(affectedRows = 0, recordExistsAfterAttempt = true)
        )
        assertEquals(
            LinkedEntityUpdateOutcome.MISSING,
            SyncPolicy.classifyMediaStatusUpdateResult(affectedRows = 0, recordExistsAfterAttempt = false)
        )

        val counts = LinkedEntityUpdateCounts()
            .record(LinkedEntityUpdateOutcome.UPDATED)
            .record(LinkedEntityUpdateOutcome.GUARDED_PROTECTED)
            .record(LinkedEntityUpdateOutcome.MISSING)
            .record(LinkedEntityUpdateOutcome.UNVERIFIED_NON_MEDIA)
        assertEquals(1, counts.updatedCount)
        assertEquals(1, counts.guardedProtectedCount)
        assertEquals(1, counts.missingCount)
        assertEquals(1, counts.unverifiedNonMediaCount)
    }

    @Test
    fun formatBulkRetryMessage_reportsZeroCleanAndMixedLinkedOutcomesAccurately() {
        val zeroMsg = SyncPolicy.formatBulkRetryMessage(BulkRetryResult(requeuedCount = 0))
        assertTrue(zeroMsg.contains("لم يُعد أي عنصر"))

        val cleanMsg = SyncPolicy.formatBulkRetryMessage(BulkRetryResult(requeuedCount = 3))
        assertTrue(cleanMsg.contains("(3)"))
        assertFalse(cleanMsg.contains("حُمي"))
        assertFalse(cleanMsg.contains("لم يُعثر"))
        assertFalse(cleanMsg.contains("بدون تأكيد"))

        val mixedMsg = SyncPolicy.formatBulkRetryMessage(
            BulkRetryResult(
                requeuedCount = 4,
                guardedMediaCount = 1,
                missingLinkedCount = 2,
                unverifiedLinkedCount = 1
            )
        )
        assertTrue(mixedMsg.contains("(4)"))
        assertTrue(mixedMsg.contains("حُمي 1"))
        assertTrue(mixedMsg.contains("لم يُعثر على 2"))
        assertTrue(mixedMsg.contains("(1 سجل غير وسائط بدون تأكيد عدد الصفوف)"))
    }

    @Test
    fun normalizeRemoteRef_rejectsNullBlankAndWhitespaceAndTrimsValid() {
        assertNull(SyncPolicy.normalizeRemoteRef(null))
        assertNull(SyncPolicy.normalizeRemoteRef(""))
        assertNull(SyncPolicy.normalizeRemoteRef("   "))
        assertNull(SyncPolicy.normalizeRemoteRef("\t\n  "))
        assertEquals("srv-media-123", SyncPolicy.normalizeRemoteRef("srv-media-123"))
        assertEquals("srv-media-123", SyncPolicy.normalizeRemoteRef("  srv-media-123  "))
    }

    /**
     * Tests the pure SyncPolicy.resolveRemoteFileRef() helper and VisitRules deletion guard;
     * Room/DAO wiring for VISIT_PHOTO, ATTACHMENT, and FOLLOWUP_PHOTO requires Robolectric/SDK.
     */
    @Test
    fun resolveRemoteFileRef_preservesExistingValidRefAgainstInvalidIncomingAcrossMediaTypes() {
        val mediaTypes = listOf("VISIT_PHOTO", "ATTACHMENT", "FOLLOWUP_PHOTO")
        val existingValid = "srv-valid-ref-001"
        mediaTypes.forEach { mediaType ->
            assertEquals(
                "Failed for $mediaType with null",
                existingValid,
                SyncPolicy.resolveRemoteFileRef(existingValid, null)
            )
            assertEquals(
                "Failed for $mediaType with blank",
                existingValid,
                SyncPolicy.resolveRemoteFileRef(existingValid, "")
            )
            assertEquals(
                "Failed for $mediaType with whitespace",
                existingValid,
                SyncPolicy.resolveRemoteFileRef(existingValid, "   \t\n")
            )
            assertEquals(
                "Failed for $mediaType with valid replacement",
                "srv-new-ref-002",
                SyncPolicy.resolveRemoteFileRef(existingValid, "  srv-new-ref-002  ")
            )
            assertNull(
                "Failed for $mediaType with both blank",
                SyncPolicy.resolveRemoteFileRef("   ", "")
            )
            assertEquals(
                "Failed for $mediaType with null existing and valid incoming",
                "srv-first-001",
                SyncPolicy.resolveRemoteFileRef(null, "srv-first-001")
            )
        }
        val preserved = SyncPolicy.resolveRemoteFileRef(existingValid, "   ")
        assertFalse(VisitRules.canDeleteLocalPhoto(SyncStatus.UPLOADED, preserved))
        assertFalse(VisitRules.canDeleteLocalPhoto(SyncStatus.FAILED, preserved))
    }

    @Test
    fun syncQueueFilters_separatesRetryableAndPermanentlyFailedWithoutBreakingLegacyModes() {
        fun item(id: String, status: SyncStatus, retryCount: Int = 0) = SyncQueueItem(
            queueId = id,
            entityType = "VISIT_PHOTO",
            entityId = "e-$id",
            operation = "UPLOAD_VISIT_PHOTO",
            syncStatus = status,
            retryCount = retryCount,
            lastError = if (status == SyncStatus.FAILED) "err-$id" else null,
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 1000L
        )
        val queue = listOf(
            item("p1", SyncStatus.PENDING_UPLOAD, 0),
            item("u1", SyncStatus.UPLOADING, 0),
            item("f0", SyncStatus.FAILED, 0),
            item("f4", SyncStatus.FAILED, SyncPolicy.MAX_AUTO_RETRIES - 1),
            item("f5", SyncStatus.FAILED, SyncPolicy.MAX_AUTO_RETRIES),
            item("f7", SyncStatus.FAILED, SyncPolicy.MAX_AUTO_RETRIES + 2),
            item("c1", SyncStatus.CONFLICT, 0),
            item("d1", SyncStatus.UPLOADED, 0)
        )
        assertEquals(8, SyncQueueFilters.filter(queue, SyncQueueFilterMode.ALL).size)
        assertEquals(
            listOf("p1", "u1"),
            SyncQueueFilters.filter(queue, SyncQueueFilterMode.PENDING).map { it.queueId }
        )
        assertEquals(
            listOf("f0", "f4", "f5", "f7"),
            SyncQueueFilters.filter(queue, SyncQueueFilterMode.FAILED).map { it.queueId }
        )
        assertEquals(
            listOf("f0", "f4"),
            SyncQueueFilters.filter(queue, SyncQueueFilterMode.RETRYABLE_FAILED).map { it.queueId }
        )
        assertEquals(
            listOf("f5", "f7"),
            SyncQueueFilters.filter(queue, SyncQueueFilterMode.PERMANENTLY_FAILED).map { it.queueId }
        )
        assertEquals(
            listOf("c1"),
            SyncQueueFilters.filter(queue, SyncQueueFilterMode.CONFLICT).map { it.queueId }
        )
        assertEquals(
            listOf("d1"),
            SyncQueueFilters.filter(queue, SyncQueueFilterMode.UPLOADED).map { it.queueId }
        )
    }
}
