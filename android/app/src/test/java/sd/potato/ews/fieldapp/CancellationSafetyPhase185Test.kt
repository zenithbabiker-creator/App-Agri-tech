package sd.potato.ews.fieldapp

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.domain.model.SyncHttpOutcome
import sd.potato.ews.fieldapp.domain.model.SyncPolicy
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.runCatchingPreservingCancellation
import java.io.IOException

/**
 * Pure JVM unit tests for Phase 1.8.5 — cancellation-propagation contracts.
 *
 * NOTE: These tests verify the shared [runCatchingPreservingCancellation] pattern used by
 * SyncWorker.doWork() and HttpSyncApiClient alongside unchanged [SyncPolicy] rules.
 * They do NOT prove Room SQLite CAS query execution, SyncWorker/WorkManager runtime
 * cancellation, or HttpURLConnection mid-flight abort behavior (all require dedicated
 * integration/instrumentation tests in an Android/Gradle test environment).
 */
class CancellationSafetyPhase185Test {

    @Test
    fun cancellationException_propagatesSameInstanceWithoutInvokingGetOrElseFallback() = runTest {
        val original = CancellationException("worker cancelled")
        var fallbackInvoked = false
        var caught: CancellationException? = null

        try {
            runCatchingPreservingCancellation<String> {
                throw original
            }.getOrElse {
                fallbackInvoked = true
                "fallback-should-never-run"
            }
        } catch (ce: CancellationException) {
            caught = ce
        }

        assertSame(original, caught)
        assertFalse(fallbackInvoked)
    }

    @Test
    fun nestedCancellationPreservingCalls_rethrowCancellationAllTheWayToCaller() = runTest {
        val original = CancellationException("nested sync cancelled")
        var outerFallbackInvoked = false
        var innerFallbackInvoked = false
        var caught: CancellationException? = null

        try {
            runCatchingPreservingCancellation<SyncHttpOutcome> {
                runCatchingPreservingCancellation<SyncHttpOutcome> {
                    throw original
                }.getOrElse { err ->
                    innerFallbackInvoked = true
                    SyncHttpOutcome.RetryableError(err.message ?: "error")
                }
            }.getOrElse {
                outerFallbackInvoked = true
                SyncHttpOutcome.RetryableError("outer-fallback")
            }
        } catch (ce: CancellationException) {
            caught = ce
        }

        assertSame(original, caught)
        assertFalse(innerFallbackInvoked)
        assertFalse(outerFallbackInvoked)
    }

    @Test
    fun ordinaryIoException_isCapturedAndMapsThroughGetOrElseAsBefore() = runTest {
        val outcome = runCatchingPreservingCancellation<SyncHttpOutcome> {
            throw IOException("network reset")
        }.getOrElse { err ->
            SyncHttpOutcome.RetryableError("تعذر الاتصال بالخادم المركزي: ${err.message}")
        }

        assertTrue(outcome is SyncHttpOutcome.RetryableError)
        val retryable = outcome as SyncHttpOutcome.RetryableError
        assertTrue(retryable.arabicMessage.contains("network reset"))
    }

    @Test
    fun syncPolicy_httpAndRetryRulesRemainUnchanged() {
        assertTrue(SyncPolicy.classifyHttpStatus(200) is SyncHttpOutcome.Success)
        assertTrue(SyncPolicy.classifyHttpStatus(409) is SyncHttpOutcome.Conflict)
        assertTrue(SyncPolicy.classifyHttpStatus(503) is SyncHttpOutcome.RetryableError)
        assertTrue(SyncPolicy.classifyHttpStatus(400) is SyncHttpOutcome.PermanentError)

        assertTrue(SyncPolicy.shouldAutoRetry(SyncStatus.PENDING_UPLOAD, 0))
        assertTrue(SyncPolicy.shouldAutoRetry(SyncStatus.FAILED, SyncPolicy.MAX_AUTO_RETRIES - 1))
        assertFalse(SyncPolicy.shouldAutoRetry(SyncStatus.FAILED, SyncPolicy.MAX_AUTO_RETRIES))
        assertFalse(SyncPolicy.shouldAutoRetry(SyncStatus.CONFLICT, 0))
        assertFalse(SyncPolicy.shouldAutoRetry(SyncStatus.UPLOADED, 0))
        assertEquals("srv-valid", SyncPolicy.resolveRemoteFileRef("srv-valid", "   "))
    }
}
