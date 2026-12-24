package sd.potato.ews.fieldapp.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import sd.potato.ews.fieldapp.core.id.UuidGenerator
import sd.potato.ews.fieldapp.data.local.AppDatabase
import sd.potato.ews.fieldapp.data.local.entity.AuditLogEntity
import sd.potato.ews.fieldapp.data.local.entity.SyncQueueEntity
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.data.mapper.toEntity
import sd.potato.ews.fieldapp.data.mapper.toResponseSyncPayload
import sd.potato.ews.fieldapp.data.mapper.toSyncPayload
import sd.potato.ews.fieldapp.domain.model.Attachment
import sd.potato.ews.fieldapp.domain.model.Diagnosis
import sd.potato.ews.fieldapp.domain.model.ExpertReview
import sd.potato.ews.fieldapp.domain.model.ExpertReviewWorkflowStatus
import sd.potato.ews.fieldapp.domain.model.ReviewRequest
import sd.potato.ews.fieldapp.domain.model.ReviewRequestStatus
import sd.potato.ews.fieldapp.domain.model.RolePermissionPolicy
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.UserRole
import sd.potato.ews.fieldapp.domain.repository.ReviewRepository

/**
 * Offline-first repository for the Field Representative app's review & diagnosis workflow.
 *
 * Strict scope & security contract:
 * - [Diagnosis] and [ExpertReview] are strictly READ-ONLY on this app.
 * - Responses and supplemental [Attachment] records are stored atomically with audit_log and sync_queue.
 * - Original visit_photos are NEVER modified, replaced, or deleted when responding to requests.
 */
class OfflineFirstReviewRepository(
    private val database: AppDatabase,
    private val json: Json = Json { encodeDefaults = true }
) : ReviewRepository {

    private val diagnosisDao = database.diagnosisDao()
    private val expertReviewDao = database.expertReviewDao()
    private val reviewRequestDao = database.reviewRequestDao()
    private val attachmentDao = database.attachmentDao()
    private val visitDao = database.visitDao()
    private val auditLogDao = database.auditLogDao()
    private val syncQueueDao = database.syncQueueDao()

    override fun observeDiagnosesForFarm(farmId: String): Flow<List<Diagnosis>> {
        return diagnosisDao.observeDiagnosesForFarm(farmId).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeDiagnosesForVisit(visitId: String): Flow<List<Diagnosis>> {
        return diagnosisDao.observeDiagnosesForVisit(visitId).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeExpertReviewsForVisit(visitId: String): Flow<List<ExpertReview>> {
        return expertReviewDao.observeReviewsForVisit(visitId).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeAllReviewRequests(): Flow<List<ReviewRequest>> {
        return reviewRequestDao.observeAllRequests().map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeOpenReviewRequestsCount(): Flow<Int> {
        return reviewRequestDao.observeOpenRequestsCount()
    }

    override fun observeReviewRequestsForFarm(farmId: String): Flow<List<ReviewRequest>> {
        return reviewRequestDao.observeRequestsForFarm(farmId).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeReviewRequestById(requestId: String): Flow<ReviewRequest?> {
        return reviewRequestDao.observeRequestById(requestId).map { it?.toDomain() }
    }

    override fun observeAttachmentsForRequest(requestId: String): Flow<List<Attachment>> {
        return attachmentDao.observeAttachmentsForRequest(requestId).map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun submitReviewRequestResponse(
        requestId: String,
        responseText: String,
        representativeName: String,
        role: UserRole,
        installationId: String
    ): Result<ReviewRequest> = runCatching {
        require(RolePermissionPolicy.canRespondToExpertRequest(role)) {
            "هذا الدور غير مخول بالرد على طلبات الخبير"
        }
        require(representativeName.isNotBlank()) { "يرجى تحديد اسم المندوب الزراعي أولاً" }
        require(installationId.isNotBlank()) { "معرف التثبيت المحلي غير متوفر" }
        val trimmedResponse = responseText.trim()
        require(trimmedResponse.isNotEmpty()) { "يرجى كتابة نص الرد على طلب الخبير" }

        val now = System.currentTimeMillis()
        val actor = representativeName.trim()

        var updatedDomain: ReviewRequest? = null

        database.withTransaction {
            val existing = requireNotNull(reviewRequestDao.getRequestByIdOnce(requestId)) {
                "تعذر العثور على طلب الخبير المطلوب"
            }
            require(existing.status != ReviewRequestStatus.CLOSED) {
                "تم إغلاق هذا الطلب ولا يمكن تعديل الرد عليه"
            }

            val updatedEntity = existing.copy(
                status = ReviewRequestStatus.RESPONDED_PENDING_SYNC,
                repResponseText = trimmedResponse,
                respondedAt = now,
                respondedBy = actor,
                updatedAt = now,
                updatedBy = actor,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
            reviewRequestDao.updateRequest(updatedEntity)

            val linkedVisit = visitDao.getVisitByIdOnce(existing.visitId)
            if (linkedVisit != null) {
                visitDao.updateVisit(
                    linkedVisit.copy(
                        expertReviewStatus = ExpertReviewWorkflowStatus.PENDING_SYNC,
                        updatedAt = now,
                        updatedBy = actor,
                        syncStatus = SyncStatus.PENDING_UPLOAD
                    )
                )
            }

            val domain = updatedEntity.toDomain()
            updatedDomain = domain

            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "REVIEW_REQUEST",
                    entityId = existing.farmId,
                    action = "RESPOND_TO_EXPERT_REQUEST",
                    actorName = actor,
                    actorRole = role,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "requestId" to existing.requestId,
                            "requestNumber" to existing.requestNumber,
                            "visitId" to existing.visitId,
                            "status" to updatedEntity.status.name
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "REVIEW_REQUEST_RESPONSE",
                    entityId = existing.requestId,
                    operation = "SUBMIT_REVIEW_REQUEST_RESPONSE",
                    payloadJson = json.encodeToString(domain.toResponseSyncPayload()),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        requireNotNull(updatedDomain)
    }

    override suspend fun attachSupplementalFileToRequest(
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
    ): Result<Attachment> = runCatching {
        require(RolePermissionPolicy.canRespondToExpertRequest(role)) {
            "هذا الدور غير مخول بإرفاق ملفات لطلبات الخبير"
        }
        require(representativeName.isNotBlank()) { "يرجى تحديد اسم المندوب الزراعي أولاً" }
        require(installationId.isNotBlank()) { "معرف التثبيت المحلي غير متوفر" }
        require(localFilePath.isNotBlank() && fileSizeBytes > 0L) { "ملف المرفق غير صالح" }

        val now = System.currentTimeMillis()
        val actor = representativeName.trim()
        val attachmentId = UuidGenerator.generateUuidV7(now)

        var savedAttachment: Attachment? = null

        database.withTransaction {
            val request = requireNotNull(reviewRequestDao.getRequestByIdOnce(requestId)) {
                "تعذر العثور على طلب الخبير المرتبط بهذا المرفق"
            }
            require(request.status != ReviewRequestStatus.CLOSED) {
                "لا يمكن إضافة مرفقات لطلب مغلق"
            }

            val attachment = Attachment(
                attachmentId = attachmentId,
                farmId = request.farmId,
                visitId = request.visitId,
                requestId = request.requestId,
                localFilePath = localFilePath,
                compressedFilePath = compressedFilePath,
                fileSizeBytes = fileSizeBytes,
                sha256Checksum = sha256Checksum,
                mimeType = mimeType,
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                capturedAtEpochMs = now,
                capturedBy = actor,
                uploadStatus = SyncStatus.PENDING_UPLOAD,
                remoteFileRef = null,
                installationId = installationId,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                createdBy = actor,
                updatedBy = actor
            )
            attachmentDao.insertAttachment(attachment.toEntity())
            savedAttachment = attachment

            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "ATTACHMENT",
                    entityId = request.farmId,
                    action = "ADD_REQUEST_SUPPLEMENTAL_ATTACHMENT",
                    actorName = actor,
                    actorRole = role,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "attachmentId" to attachmentId,
                            "requestId" to request.requestId,
                            "visitId" to request.visitId,
                            "sha256" to sha256Checksum
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "ATTACHMENT",
                    entityId = attachmentId,
                    operation = "UPLOAD_REQUEST_ATTACHMENT",
                    payloadJson = json.encodeToString(attachment.toSyncPayload()),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        requireNotNull(savedAttachment)
    }
}
