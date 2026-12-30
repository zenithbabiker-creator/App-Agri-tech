package sd.potato.ews.fieldapp.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import sd.potato.ews.fieldapp.domain.model.SyncHttpOutcome
import sd.potato.ews.fieldapp.domain.model.SyncPolicy
import sd.potato.ews.fieldapp.domain.model.runCatchingPreservingCancellation
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

@Serializable
data class SyncPushEnvelope(
    val queueId: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val installationId: String,
    val payloadJson: String,
    val sentAtEpochMs: Long
)

@Serializable
data class SyncPushResponseDto(
    val accepted: Boolean = true,
    val remoteRef: String? = null,
    val message: String? = null
)

@Serializable
data class ServerDiagnosisDto(
    val diagnosisId: String,
    val farmId: String,
    val visitId: String,
    val diagnosisStatus: String,
    val diseaseOrStressName: String? = null,
    val conditionCategory: String = "UNKNOWN",
    val expertName: String? = null,
    val expertExaminedAtEpochMs: Long? = null,
    val diagnosisConfirmedAtEpochMs: Long? = null,
    val diagnosisMethod: String = "UNKNOWN",
    val confidenceLevel: String = "UNKNOWN",
    val expertNotes: String? = null,
    val installationId: String = "server",
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String = "expert",
    val updatedBy: String = "expert"
)

@Serializable
data class ServerExpertReviewDto(
    val reviewId: String,
    val farmId: String,
    val visitId: String,
    val workflowStatus: String,
    val expertName: String? = null,
    val reviewedAtEpochMs: Long,
    val summaryNotes: String? = null,
    val installationId: String = "server",
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String = "expert",
    val updatedBy: String = "expert"
)

@Serializable
data class ServerReviewRequestDto(
    val requestId: String,
    val requestNumber: String,
    val farmId: String,
    val visitId: String,
    val expertName: String? = null,
    val requestedAtEpochMs: Long,
    val requestedDetails: String,
    val status: String,
    val repResponseText: String? = null,
    val respondedAtEpochMs: Long? = null,
    val respondedBy: String? = null,
    val installationId: String = "server",
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String = "expert",
    val updatedBy: String = "expert"
)

@Serializable
data class ServerPullResponseDto(
    val serverTimeEpochMs: Long = System.currentTimeMillis(),
    val diagnoses: List<ServerDiagnosisDto> = emptyList(),
    val expertReviews: List<ServerExpertReviewDto> = emptyList(),
    val reviewRequests: List<ServerReviewRequestDto> = emptyList()
)

interface SyncApiClient {
    suspend fun pushEntity(
        baseUrl: String,
        envelope: SyncPushEnvelope
    ): SyncHttpOutcome

    suspend fun uploadMediaFile(
        baseUrl: String,
        entityType: String,
        entityId: String,
        queueId: String,
        installationId: String,
        file: File,
        sha256Checksum: String,
        mimeType: String = "image/jpeg",
        originalSha256Checksum: String? = null
    ): SyncHttpOutcome

    suspend fun pullExpertReviews(
        baseUrl: String,
        installationId: String,
        sinceEpochMs: Long?
    ): Result<ServerPullResponseDto>
}

/**
 * Standard Android/JDK REST client powered by [HttpURLConnection].
 * Avoids heavy external networking dependencies and contains ZERO hardcoded keys or endpoints.
 */
class HttpSyncApiClient(
    private val json: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    },
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 30_000
) : SyncApiClient {

    override suspend fun pushEntity(
        baseUrl: String,
        envelope: SyncPushEnvelope
    ): SyncHttpOutcome {
        val urlErr = SyncPolicy.validateServerBaseUrl(baseUrl)
        if (urlErr != null) {
            return SyncHttpOutcome.PermanentError(urlErr, httpCode = 0)
        }

        val cleanBase = baseUrl.trim().trimEnd('/')
        val endpoint = "$cleanBase/api/v1/field/sync/push"

        return runCatchingPreservingCancellation {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Idempotency-Key", envelope.queueId)
                setRequestProperty("X-Installation-Id", envelope.installationId)
            }
            try {
                val bodyBytes = json.encodeToString(envelope).toByteArray(Charsets.UTF_8)
                conn.setFixedLengthStreamingMode(bodyBytes.size)
                conn.outputStream.use { out -> out.write(bodyBytes) }

                val code = conn.responseCode
                val responseText = readBodySafely(conn, isError = code >= 400)
                val parsed = runCatching {
                    if (responseText.isNotBlank()) json.decodeFromString<SyncPushResponseDto>(responseText) else null
                }.getOrNull()

                when (val outcome = SyncPolicy.classifyHttpStatus(code, parsed?.message)) {
                    is SyncHttpOutcome.Success -> SyncHttpOutcome.Success(
                        remoteRef = SyncPolicy.normalizeRemoteRef(parsed?.remoteRef)
                    )
                    else -> outcome
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            SyncHttpOutcome.RetryableError(
                arabicMessage = "تعذر الاتصال بالخادم المركزي: ${err.message ?: "خطأ شبكة"}"
            )
        }
    }

    override suspend fun uploadMediaFile(
        baseUrl: String,
        entityType: String,
        entityId: String,
        queueId: String,
        installationId: String,
        file: File,
        sha256Checksum: String,
        mimeType: String,
        originalSha256Checksum: String?
    ): SyncHttpOutcome {
        if (!file.exists() || file.length() <= 0L) {
            return SyncHttpOutcome.PermanentError(
                arabicMessage = "ملف الصورة المحلي غير موجود أو فارغ",
                httpCode = 0
            )
        }
        val urlErr = SyncPolicy.validateServerBaseUrl(baseUrl)
        if (urlErr != null) {
            return SyncHttpOutcome.PermanentError(urlErr, httpCode = 0)
        }

        val cleanBase = baseUrl.trim().trimEnd('/')
        val endpoint = "$cleanBase/api/v1/field/media/upload"

        return runCatchingPreservingCancellation {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", mimeType)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Idempotency-Key", queueId)
                setRequestProperty("X-Installation-Id", installationId)
                setRequestProperty("X-Entity-Type", entityType)
                setRequestProperty("X-Entity-Id", entityId)
                setRequestProperty("X-Content-SHA256", sha256Checksum)
                if (!originalSha256Checksum.isNullOrBlank()) {
                    setRequestProperty("X-Original-SHA256", originalSha256Checksum)
                }
                setFixedLengthStreamingMode(file.length())
            }
            try {
                FileInputStream(file).use { input ->
                    conn.outputStream.use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                val code = conn.responseCode
                val responseText = readBodySafely(conn, isError = code >= 400)
                val parsed = runCatching {
                    if (responseText.isNotBlank()) json.decodeFromString<SyncPushResponseDto>(responseText) else null
                }.getOrNull()

                when (val outcome = SyncPolicy.classifyHttpStatus(code, parsed?.message)) {
                    is SyncHttpOutcome.Success -> SyncHttpOutcome.Success(
                        remoteRef = SyncPolicy.normalizeRemoteRef(parsed?.remoteRef)
                    )
                    else -> outcome
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            SyncHttpOutcome.RetryableError(
                arabicMessage = "تعذر رفع الصورة: ${err.message ?: "خطأ شبكة"}"
            )
        }
    }

    override suspend fun pullExpertReviews(
        baseUrl: String,
        installationId: String,
        sinceEpochMs: Long?
    ): Result<ServerPullResponseDto> = runCatchingPreservingCancellation {
        val urlErr = SyncPolicy.validateServerBaseUrl(baseUrl)
        require(urlErr == null) { urlErr ?: "رابط الخادم غير صالح" }

        val cleanBase = baseUrl.trim().trimEnd('/')
        val query = buildString {
            append("installationId=").append(URLEncoder.encode(installationId, Charsets.UTF_8.name()))
            if (sinceEpochMs != null) {
                append("&since=").append(sinceEpochMs)
            }
        }
        val endpoint = "$cleanBase/api/v1/field/reviews/pull?$query"

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-Installation-Id", installationId)
        }
        try {
            val code = conn.responseCode
            val body = readBodySafely(conn, isError = code >= 400)
            check(code in 200..299) {
                "فشل جلب مراجعات الخبير من الخادم (HTTP $code)"
            }
            if (body.isBlank()) ServerPullResponseDto()
            else json.decodeFromString<ServerPullResponseDto>(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun readBodySafely(conn: HttpURLConnection, isError: Boolean): String {
        val stream = if (isError) conn.errorStream else conn.inputStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    }
}
