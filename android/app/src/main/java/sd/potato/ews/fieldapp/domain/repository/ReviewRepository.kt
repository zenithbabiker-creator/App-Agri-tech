package sd.potato.ews.fieldapp.domain.repository

import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.domain.model.Attachment
import sd.potato.ews.fieldapp.domain.model.Diagnosis
import sd.potato.ews.fieldapp.domain.model.ExpertReview
import sd.potato.ews.fieldapp.domain.model.ReviewRequest
import sd.potato.ews.fieldapp.domain.model.UserRole

/**
 * Field Representative review & diagnosis repository contract.
 *
 * Notice: Diagnoses and expert reviews are read-only for the Field Representative role;
 * only future server sync (Phase 6) may ingest records authored by the separate Expert app.
 */
interface ReviewRepository {

    fun observeDiagnosesForFarm(farmId: String): Flow<List<Diagnosis>>

    fun observeDiagnosesForVisit(visitId: String): Flow<List<Diagnosis>>

    fun observeExpertReviewsForVisit(visitId: String): Flow<List<ExpertReview>>

    fun observeAllReviewRequests(): Flow<List<ReviewRequest>>

    fun observeOpenReviewRequestsCount(): Flow<Int>

    fun observeReviewRequestsForFarm(farmId: String): Flow<List<ReviewRequest>>

    fun observeReviewRequestById(requestId: String): Flow<ReviewRequest?>

    fun observeAttachmentsForRequest(requestId: String): Flow<List<Attachment>>

    /**
     * Submits a Field Representative response to an expert request locally and queues it for sync.
     * Never modifies or deletes historical photos or previous visit data.
     */
    suspend fun submitReviewRequestResponse(
        requestId: String,
        responseText: String,
        representativeName: String,
        role: UserRole,
        installationId: String
    ): Result<ReviewRequest>

    /**
     * Attaches a supplemental photo/file specifically to an expert request
     * without replacing original [VisitPhoto] entries.
     */
    suspend fun attachSupplementalFileToRequest(
        requestId: String,
        localFilePath: String,
        compressedFilePath: String?,
        fileSizeBytes: Long,
        sha256Checksum: String,
        mimeType: String,
        notes: String?,
        representativeName: String,
        role: UserRole,
        installationId: String
    ): Result<Attachment>
}
