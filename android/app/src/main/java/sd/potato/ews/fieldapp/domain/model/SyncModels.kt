package sd.potato.ews.fieldapp.domain.model

import kotlin.coroutines.cancellation.CancellationException

data class SyncQueueSummary(
    val pendingCount: Int = 0,
    val uploadingCount: Int = 0,
    val failedCount: Int = 0,
    val conflictCount: Int = 0,
    val uploadedCount: Int = 0,
    val permanentlyFailedCount: Int = 0
) {
    val retryableFailedCount: Int
        get() = (failedCount - permanentlyFailedCount).coerceAtLeast(0)

    val totalActionable: Int
        get() = pendingCount + retryableFailedCount + conflictCount
}

data class SyncRunReport(
    val succeededCount: Int = 0,
    val failedCount: Int = 0,
    val permanentFailedCount: Int = 0,
    val conflictCount: Int = 0,
    val skippedCount: Int = 0,
    val pulledDiagnosesCount: Int = 0,
    val pulledReviewsCount: Int = 0,
    val pulledRequestsCount: Int = 0,
    val message: String = "",
    val wasConfigured: Boolean = true,
    val completedAtEpochMs: Long = System.currentTimeMillis()
)

sealed interface SyncHttpOutcome {
    data class Success(val remoteRef: String? = null) : SyncHttpOutcome
    data class Conflict(val arabicMessage: String) : SyncHttpOutcome
    data class RetryableError(val arabicMessage: String, val httpCode: Int? = null) : SyncHttpOutcome
    data class PermanentError(val arabicMessage: String, val httpCode: Int) : SyncHttpOutcome
}

/**
 * Outcome of attempting to update a single linked entity's local sync status.
 */
enum class LinkedEntityUpdateOutcome {
    UPDATED,
    GUARDED_PROTECTED,
    MISSING,
    UNVERIFIED_NON_MEDIA
}

/**
 * Aggregated linked-entity update tallies separating updated, guard-protected,
 * missing, and unverified non-media outcomes.
 */
data class LinkedEntityUpdateCounts(
    val updatedCount: Int = 0,
    val guardedProtectedCount: Int = 0,
    val missingCount: Int = 0,
    val unverifiedNonMediaCount: Int = 0
) {
    fun record(outcome: LinkedEntityUpdateOutcome): LinkedEntityUpdateCounts = when (outcome) {
        LinkedEntityUpdateOutcome.UPDATED -> copy(updatedCount = updatedCount + 1)
        LinkedEntityUpdateOutcome.GUARDED_PROTECTED -> copy(guardedProtectedCount = guardedProtectedCount + 1)
        LinkedEntityUpdateOutcome.MISSING -> copy(missingCount = missingCount + 1)
        LinkedEntityUpdateOutcome.UNVERIFIED_NON_MEDIA -> copy(unverifiedNonMediaCount = unverifiedNonMediaCount + 1)
    }
}

/**
 * Explicit outcome of a single-item manual retry attempt.
 */
sealed interface RetryQueueItemResult {
    data class Requeued(
        val linkedEntityUpdate: LinkedEntityUpdateOutcome = LinkedEntityUpdateOutcome.UPDATED
    ) : RetryQueueItemResult
    data object NotFound : RetryQueueItemResult
    data object NotEligible : RetryQueueItemResult
    data object ConfirmationRequired : RetryQueueItemResult
    data object ConcurrentModification : RetryQueueItemResult
}

/**
 * Outcome of a bulk retry operation preserving the exact SQLite queue row count
 * alongside linked-entity update outcomes.
 */
data class BulkRetryResult(
    val requeuedCount: Int,
    val guardedMediaCount: Int = 0,
    val missingLinkedCount: Int = 0,
    val unverifiedLinkedCount: Int = 0
)

/**
 * Executes a suspending block and captures non-cancellation failures while always
 * rethrowing [CancellationException] to preserve structured concurrency.
 */
suspend fun <T> runCatchingPreservingCancellation(block: suspend () -> T): Result<T> {
    return try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (err: Throwable) {
        Result.failure(err)
    }
}

/**
 * Pure Kotlin synchronization rules and conflict/retry policies (testable without Android).
 */
object SyncPolicy {

    const val MAX_AUTO_RETRIES = 5

    /**
     * Enforces HTTPS for remote central server endpoints.
     * Plain HTTP is permitted strictly for localhost / Android emulator loopback during development.
     */
    fun validateServerBaseUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null // Empty means offline-only mode (valid)
        val lower = trimmed.lowercase()
        val isHttps = lower.startsWith("https://")
        val isLocalDevHttp = lower.startsWith("http://localhost") ||
            lower.startsWith("http://127.0.0.1") ||
            lower.startsWith("http://10.0.2.2")
        if (!isHttps && !isLocalDevHttp) {
            return "يجب أن يبدأ رابط الخادم المركزي بـ https:// لحماية بيانات المزارع"
        }
        if (trimmed.contains(" ")) {
            return "رابط الخادم لا يجب أن يحتوي على مسافات"
        }
        return null
    }

    /**
     * Maps HTTP status codes to conservative offline-first queue states.
     * HTTP 409 ALWAYS produces CONFLICT so scientific records are never silently overwritten.
     */
    fun classifyHttpStatus(statusCode: Int, serverMessage: String? = null): SyncHttpOutcome {
        val detail = serverMessage?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            statusCode in 200..299 -> SyncHttpOutcome.Success()
            statusCode == 409 -> SyncHttpOutcome.Conflict(
                detail ?: "تعارض بين النسخة المحلية ونسخة الخادم — يتطلب مراجعة يدوية"
            )
            statusCode == 408 || statusCode == 429 || statusCode >= 500 -> SyncHttpOutcome.RetryableError(
                arabicMessage = detail ?: "تعذر إتمام الرفع حالياً (HTTP $statusCode) — ستُعاد المحاولة تلقائياً",
                httpCode = statusCode
            )
            else -> SyncHttpOutcome.PermanentError(
                arabicMessage = detail ?: "رفض الخادم الطلب (HTTP $statusCode) — تحقق من البيانات أو الصلاحيات",
                httpCode = statusCode
            )
        }
    }

    fun shouldAutoRetry(itemStatus: SyncStatus, retryCount: Int): Boolean {
        if (itemStatus == SyncStatus.CONFLICT || itemStatus == SyncStatus.UPLOADED) return false
        return retryCount < MAX_AUTO_RETRIES
    }

    fun isPermanentlyFailed(itemStatus: SyncStatus, retryCount: Int): Boolean {
        return itemStatus == SyncStatus.FAILED && retryCount >= MAX_AUTO_RETRIES
    }

    fun isRetryableFailure(itemStatus: SyncStatus, retryCount: Int): Boolean {
        return itemStatus == SyncStatus.FAILED && retryCount < MAX_AUTO_RETRIES
    }

    fun requiresManualConfirmationBeforeRetry(itemStatus: SyncStatus, retryCount: Int): Boolean {
        return itemStatus == SyncStatus.CONFLICT || isPermanentlyFailed(itemStatus, retryCount)
    }

    fun shouldScheduleAutoRetry(failedCount: Int, permanentFailedCount: Int): Boolean {
        return (failedCount - permanentFailedCount) > 0
    }

    /**
     * Normalizes an incoming server remote reference by trimming whitespace and rejecting blank values.
     */
    fun normalizeRemoteRef(rawRef: String?): String? {
        return rawRef?.trim()?.takeIf { it.isNotEmpty() }
    }

    /**
     * Preserves an existing valid remote reference when the incoming reference is null, empty, or whitespace-only.
     */
    fun resolveRemoteFileRef(existingRef: String?, incomingRef: String?): String? {
        val cleanExisting = normalizeRemoteRef(existingRef)
        val cleanIncoming = normalizeRemoteRef(incomingRef)
        return cleanIncoming ?: cleanExisting
    }

    /**
     * Classifies the outcome of a guarded media updateUploadStatus() call so missing rows
     * are never misreported as guard-protected uploaded rows.
     */
    fun classifyMediaStatusUpdateResult(
        affectedRows: Int,
        recordExistsAfterAttempt: Boolean
    ): LinkedEntityUpdateOutcome = when {
        affectedRows > 0 -> LinkedEntityUpdateOutcome.UPDATED
        recordExistsAfterAttempt -> LinkedEntityUpdateOutcome.GUARDED_PROTECTED
        else -> LinkedEntityUpdateOutcome.MISSING
    }

    /**
     * Formats an accurate Arabic summary message for a bulk retry operation.
     */
    fun formatBulkRetryMessage(result: BulkRetryResult): String {
        if (result.requeuedCount <= 0) {
            return "لم يُعد أي عنصر — لا توجد عناصر فاشلة قابلة لإعادة المحاولة الجماعية حالياً، والعناصر المتوقفة نهائياً تُراجع يدوياً."
        }
        return buildString {
            append("أُعيدت العناصر الفاشلة القابلة للمحاولة فقط (${result.requeuedCount}) إلى قائمة انتظار المزامنة")
            if (result.guardedMediaCount > 0) {
                append("، وحُمي ${result.guardedMediaCount} سجل وسائط مرفوع من تغيير الحالة")
            }
            if (result.missingLinkedCount > 0) {
                append("، ولم يُعثر على ${result.missingLinkedCount} سجل مرتبط محلياً")
            }
            if (result.unverifiedLinkedCount > 0) {
                append(" (${result.unverifiedLinkedCount} سجل غير وسائط بدون تأكيد عدد الصفوف)")
            }
            append(".")
        }
    }

    /**
     * Exponential backoff delay capped at 60 minutes.
     */
    fun computeBackoffMinutes(retryCount: Int): Long {
        val safeRetry = retryCount.coerceAtLeast(0).coerceAtMost(6)
        return (1L shl safeRetry).coerceAtMost(60L)
    }
}

enum class SyncQueueFilterMode(val arabicLabel: String) {
    ALL("الكل"),
    PENDING("بانتظار الرفع"),
    FAILED("فشلت"),
    RETRYABLE_FAILED("قابلة للإعادة"),
    PERMANENTLY_FAILED("متوقفة نهائياً"),
    CONFLICT("تعارض"),
    UPLOADED("تم الرفع")
}

object SyncQueueFilters {
    fun filter(
        items: List<SyncQueueItem>,
        mode: SyncQueueFilterMode
    ): List<SyncQueueItem> {
        return when (mode) {
            SyncQueueFilterMode.ALL -> items
            SyncQueueFilterMode.PENDING -> items.filter {
                it.syncStatus == SyncStatus.PENDING_UPLOAD ||
                    it.syncStatus == SyncStatus.UPLOADING ||
                    it.syncStatus == SyncStatus.LOCAL_ONLY
            }
            SyncQueueFilterMode.FAILED -> items.filter { it.syncStatus == SyncStatus.FAILED }
            SyncQueueFilterMode.RETRYABLE_FAILED -> items.filter {
                SyncPolicy.isRetryableFailure(it.syncStatus, it.retryCount)
            }
            SyncQueueFilterMode.PERMANENTLY_FAILED -> items.filter {
                SyncPolicy.isPermanentlyFailed(it.syncStatus, it.retryCount)
            }
            SyncQueueFilterMode.CONFLICT -> items.filter { it.syncStatus == SyncStatus.CONFLICT }
            SyncQueueFilterMode.UPLOADED -> items.filter { it.syncStatus == SyncStatus.UPLOADED }
        }
    }
}
