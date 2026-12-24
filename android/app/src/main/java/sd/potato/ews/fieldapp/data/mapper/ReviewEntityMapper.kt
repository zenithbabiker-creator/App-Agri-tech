package sd.potato.ews.fieldapp.data.mapper

import kotlinx.serialization.Serializable
import sd.potato.ews.fieldapp.data.local.entity.AttachmentEntity
import sd.potato.ews.fieldapp.data.local.entity.DiagnosisEntity
import sd.potato.ews.fieldapp.data.local.entity.ExpertReviewEntity
import sd.potato.ews.fieldapp.data.local.entity.ReviewRequestEntity
import sd.potato.ews.fieldapp.domain.model.Attachment
import sd.potato.ews.fieldapp.domain.model.Diagnosis
import sd.potato.ews.fieldapp.domain.model.ExpertReview
import sd.potato.ews.fieldapp.domain.model.ReviewRequest

@Serializable
data class ReviewRequestResponseSyncPayload(
    val requestId: String,
    val requestNumber: String,
    val farmId: String,
    val visitId: String,
    val status: String,
    val repResponseText: String,
    val respondedAtEpochMs: Long,
    val respondedBy: String,
    val installationId: String,
    val updatedAtEpochMs: Long,
    val updatedBy: String
)

@Serializable
data class AttachmentSyncPayload(
    val attachmentId: String,
    val farmId: String,
    val visitId: String,
    val requestId: String?,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val mimeType: String,
    val notes: String?,
    val capturedAtEpochMs: Long,
    val capturedBy: String,
    val uploadStatus: String,
    val remoteFileRef: String?,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

fun DiagnosisEntity.toDomain(): Diagnosis = Diagnosis(
    diagnosisId = diagnosisId,
    farmId = farmId,
    visitId = visitId,
    diagnosisStatus = diagnosisStatus,
    diseaseOrStressName = diseaseOrStressName,
    conditionCategory = conditionCategory,
    expertName = expertName,
    expertExaminedAtEpochMs = expertExaminedAt,
    diagnosisConfirmedAtEpochMs = diagnosisConfirmedAt,
    diagnosisMethod = diagnosisMethod,
    confidenceLevel = confidenceLevel,
    expertNotes = expertNotes,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun ExpertReviewEntity.toDomain(): ExpertReview = ExpertReview(
    reviewId = reviewId,
    farmId = farmId,
    visitId = visitId,
    workflowStatus = workflowStatus,
    expertName = expertName,
    reviewedAtEpochMs = reviewedAt,
    summaryNotes = summaryNotes,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun ReviewRequestEntity.toDomain(): ReviewRequest = ReviewRequest(
    requestId = requestId,
    requestNumber = requestNumber,
    farmId = farmId,
    visitId = visitId,
    expertName = expertName,
    requestedAtEpochMs = requestedAt,
    requestedDetails = requestedDetails,
    status = status,
    repResponseText = repResponseText,
    respondedAtEpochMs = respondedAt,
    respondedBy = respondedBy,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun AttachmentEntity.toDomain(): Attachment = Attachment(
    attachmentId = attachmentId,
    farmId = farmId,
    visitId = visitId,
    requestId = requestId,
    localFilePath = localFilePath,
    compressedFilePath = compressedFilePath,
    fileSizeBytes = fileSizeBytes,
    sha256Checksum = sha256Checksum,
    mimeType = mimeType,
    notes = notes,
    capturedAtEpochMs = capturedAt,
    capturedBy = capturedBy,
    uploadStatus = uploadStatus,
    remoteFileRef = remoteFileRef,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy
)

fun Attachment.toEntity(): AttachmentEntity = AttachmentEntity(
    attachmentId = attachmentId,
    farmId = farmId,
    visitId = visitId,
    requestId = requestId,
    localFilePath = localFilePath,
    compressedFilePath = compressedFilePath,
    fileSizeBytes = fileSizeBytes,
    sha256Checksum = sha256Checksum,
    mimeType = mimeType,
    notes = notes,
    capturedAt = capturedAtEpochMs,
    capturedBy = capturedBy,
    uploadStatus = uploadStatus,
    remoteFileRef = remoteFileRef,
    installationId = installationId,
    createdAt = createdAtEpochMs,
    updatedAt = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)

fun ReviewRequest.toResponseSyncPayload(): ReviewRequestResponseSyncPayload =
    ReviewRequestResponseSyncPayload(
        requestId = requestId,
        requestNumber = requestNumber,
        farmId = farmId,
        visitId = visitId,
        status = status.name,
        repResponseText = repResponseText.orEmpty(),
        respondedAtEpochMs = respondedAtEpochMs ?: updatedAtEpochMs,
        respondedBy = respondedBy ?: updatedBy,
        installationId = installationId,
        updatedAtEpochMs = updatedAtEpochMs,
        updatedBy = updatedBy
    )

fun Attachment.toSyncPayload(): AttachmentSyncPayload = AttachmentSyncPayload(
    attachmentId = attachmentId,
    farmId = farmId,
    visitId = visitId,
    requestId = requestId,
    fileSizeBytes = fileSizeBytes,
    sha256Checksum = sha256Checksum,
    mimeType = mimeType,
    notes = notes,
    capturedAtEpochMs = capturedAtEpochMs,
    capturedBy = capturedBy,
    uploadStatus = uploadStatus.name,
    remoteFileRef = remoteFileRef,
    installationId = installationId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)
