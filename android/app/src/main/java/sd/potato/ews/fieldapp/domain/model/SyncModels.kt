package sd.potato.ews.fieldapp.domain.model

data class SyncQueueSummary(
    val pendingCount: Int = 0,
    val uploadingCount: Int = 0,
    val failedCount: Int = 0,
    val conflictCount: Int = 0,
    val uploadedCount: Int = 0
) {
    val totalActionable: Int
        get() = pendingCount + failedCount + conflictCount
}

data class SyncRunReport(
    val succeededCount: Int = 0,
    val failedCount: Int = 0,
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
            SyncQueueFilterMode.CONFLICT -> items.filter { it.syncStatus == SyncStatus.CONFLICT }
            SyncQueueFilterMode.UPLOADED -> items.filter { it.syncStatus == SyncStatus.UPLOADED }
        }
    }
}
