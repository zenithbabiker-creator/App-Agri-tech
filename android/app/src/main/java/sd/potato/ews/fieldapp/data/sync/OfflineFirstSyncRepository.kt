package sd.potato.ews.fieldapp.data.sync

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import sd.potato.ews.fieldapp.core.datastore.AppPreferencesDataStore
import sd.potato.ews.fieldapp.core.id.UuidGenerator
import sd.potato.ews.fieldapp.data.local.AppDatabase
import sd.potato.ews.fieldapp.data.local.entity.AuditLogEntity
import sd.potato.ews.fieldapp.data.local.entity.DiagnosisEntity
import sd.potato.ews.fieldapp.data.local.entity.ExpertReviewEntity
import sd.potato.ews.fieldapp.data.local.entity.ReviewRequestEntity
import sd.potato.ews.fieldapp.data.local.entity.SyncQueueEntity
import sd.potato.ews.fieldapp.data.remote.ServerDiagnosisDto
import sd.potato.ews.fieldapp.data.remote.ServerExpertReviewDto
import sd.potato.ews.fieldapp.data.remote.ServerReviewRequestDto
import sd.potato.ews.fieldapp.data.remote.SyncApiClient
import sd.potato.ews.fieldapp.data.remote.SyncPushEnvelope
import sd.potato.ews.fieldapp.domain.model.BulkRetryResult
import sd.potato.ews.fieldapp.domain.model.ConditionCategory
import sd.potato.ews.fieldapp.domain.model.ConfidenceLevel
import sd.potato.ews.fieldapp.domain.model.DiagnosisMethod
import sd.potato.ews.fieldapp.domain.model.DiagnosisStatus
import sd.potato.ews.fieldapp.domain.model.ExpertReviewWorkflowStatus
import sd.potato.ews.fieldapp.domain.model.LinkedEntityUpdateCounts
import sd.potato.ews.fieldapp.domain.model.LinkedEntityUpdateOutcome
import sd.potato.ews.fieldapp.domain.model.ReviewRequestStatus
import sd.potato.ews.fieldapp.domain.model.RetryQueueItemResult
import sd.potato.ews.fieldapp.domain.model.SyncHttpOutcome
import sd.potato.ews.fieldapp.domain.model.SyncPolicy
import sd.potato.ews.fieldapp.domain.model.SyncQueueItem
import sd.potato.ews.fieldapp.domain.model.SyncQueueSummary
import sd.potato.ews.fieldapp.domain.model.SyncRunReport
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.UserRole
import sd.potato.ews.fieldapp.domain.repository.SyncRepository
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale

/**
 * Offline-first synchronization engine coordinating:
 * 1. Idempotent JSON pushes from `sync_queue` using immutable entity UUIDs.
 * 2. Checksum-verified binary photo uploads (never deleting local originals).
 * 3. Read-only server pulls of expert diagnoses, reviews, and review requests.
 * 4. Conservative conflict isolation (HTTP 409 -> CONFLICT, never silent overwrite).
 */
class OfflineFirstSyncRepository(
    private val database: AppDatabase,
    private val preferencesDataStore: AppPreferencesDataStore,
    private val apiClient: SyncApiClient,
    private val json: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
) : SyncRepository {

    private val syncQueueDao = database.syncQueueDao()
    private val auditLogDao = database.auditLogDao()
    private val farmDao = database.farmDao()
    private val farmBoundaryDao = database.farmBoundaryDao()
    private val affectedAreaDao = database.affectedAreaDao()
    private val visitDao = database.visitDao()
    private val visitSymptomDao = database.visitSymptomDao()
    private val visitPhotoDao = database.visitPhotoDao()
    private val attachmentDao = database.attachmentDao()
    private val treatmentDao = database.treatmentDao()
    private val treatmentFollowUpDao = database.treatmentFollowUpDao()
    private val followUpPhotoDao = database.followUpPhotoDao()
    private val diagnosisDao = database.diagnosisDao()
    private val expertReviewDao = database.expertReviewDao()
    private val reviewRequestDao = database.reviewRequestDao()

    override fun observeAllQueueItems(): Flow<List<SyncQueueItem>> {
        return syncQueueDao.observeAllQueueItems().map { rows ->
            rows.map { row ->
                SyncQueueItem(
                    queueId = row.queueId,
                    entityType = row.entityType,
                    entityId = row.entityId,
                    operation = row.operation,
                    syncStatus = row.syncStatus,
                    retryCount = row.retryCount,
                    lastError = row.lastError,
                    createdAtEpochMs = row.createdAt,
                    updatedAtEpochMs = row.updatedAt
                )
            }
        }
    }

    override fun observeQueueSummary(): Flow<SyncQueueSummary> {
        return combine(
            syncQueueDao.observeCountByStatus(SyncStatus.PENDING_UPLOAD),
            syncQueueDao.observeCountByStatus(SyncStatus.UPLOADING),
            syncQueueDao.observeCountByStatus(SyncStatus.FAILED),
            syncQueueDao.observeCountByStatus(SyncStatus.CONFLICT),
            syncQueueDao.observeCountByStatus(SyncStatus.UPLOADED)
        ) { pending, uploading, failed, conflict, uploaded ->
            SyncQueueSummary(
                pendingCount = pending,
                uploadingCount = uploading,
                failedCount = failed,
                conflictCount = conflict,
                uploadedCount = uploaded
            )
        }.combine(
            syncQueueDao.observePermanentlyFailedCount(SyncPolicy.MAX_AUTO_RETRIES)
        ) { summary, permanentlyFailed ->
            summary.copy(permanentlyFailedCount = permanentlyFailed)
        }
    }

    override suspend fun retryQueueItem(
        queueId: String,
        confirmPermanentOrConflict: Boolean
    ): RetryQueueItemResult {
        val now = System.currentTimeMillis()
        return database.withTransaction {
            val item = syncQueueDao.getQueueItemByIdOnce(queueId)
                ?: return@withTransaction RetryQueueItemResult.NotFound
            if (item.syncStatus != SyncStatus.FAILED && item.syncStatus != SyncStatus.CONFLICT) {
                return@withTransaction RetryQueueItemResult.NotEligible
            }
            val requiresConfirmation = SyncPolicy.requiresManualConfirmationBeforeRetry(
                itemStatus = item.syncStatus,
                retryCount = item.retryCount
            )
            if (requiresConfirmation && !confirmPermanentOrConflict) {
                return@withTransaction RetryQueueItemResult.ConfirmationRequired
            }
            val updatedRows = if (requiresConfirmation) {
                syncQueueDao.resetConfirmedItemForManualRetry(queueId = queueId, updatedAt = now)
            } else {
                syncQueueDao.resetRetryableItemForManualRetry(
                    queueId = queueId,
                    maxRetries = SyncPolicy.MAX_AUTO_RETRIES,
                    updatedAt = now
                )
            }
            if (updatedRows != 1) {
                return@withTransaction RetryQueueItemResult.ConcurrentModification
            }
            val linkedOutcome = updateLinkedEntitySyncStatus(
                entityType = item.entityType,
                entityId = item.entityId,
                newStatus = SyncStatus.PENDING_UPLOAD,
                remoteRef = null,
                now = now
            )
            RetryQueueItemResult.Requeued(linkedEntityUpdate = linkedOutcome)
        }
    }

    override suspend fun retryAllFailedItems(): Int {
        return retryAllFailedItemsDetailed().requeuedCount
    }

    override suspend fun retryAllFailedItemsDetailed(): BulkRetryResult {
        val now = System.currentTimeMillis()
        return database.withTransaction {
            val retryableItems = syncQueueDao.getRetryableFailedItemsOnce(SyncPolicy.MAX_AUTO_RETRIES)
            if (retryableItems.isEmpty()) return@withTransaction BulkRetryResult(requeuedCount = 0)
            val updatedCount = syncQueueDao.resetRetryableFailedForRetry(
                maxRetries = SyncPolicy.MAX_AUTO_RETRIES,
                updatedAt = now
            )
            var linkedCounts = LinkedEntityUpdateCounts()
            if (updatedCount > 0) {
                retryableItems.forEach { item ->
                    val outcome = updateLinkedEntitySyncStatus(
                        entityType = item.entityType,
                        entityId = item.entityId,
                        newStatus = SyncStatus.PENDING_UPLOAD,
                        remoteRef = null,
                        now = now
                    )
                    linkedCounts = linkedCounts.record(outcome)
                }
            }
            BulkRetryResult(
                requeuedCount = updatedCount,
                guardedMediaCount = linkedCounts.guardedProtectedCount,
                missingLinkedCount = linkedCounts.missingCount,
                unverifiedLinkedCount = linkedCounts.unverifiedNonMediaCount
            )
        }
    }

    override suspend fun runSyncOnce(): SyncRunReport {
        val prefs = preferencesDataStore.preferencesFlow.first()
        val installationId = preferencesDataStore.ensureInstallationId()
        val baseUrl = prefs.apiBaseUrl.trim()

        if (baseUrl.isEmpty()) {
            return SyncRunReport(
                wasConfigured = false,
                message = "لم يُضبط رابط الخادم المركزي بعد — تظل جميع البيانات محفوظة محلياً بأمان."
            )
        }

        val urlValidationError = SyncPolicy.validateServerBaseUrl(baseUrl)
        if (urlValidationError != null) {
            return SyncRunReport(
                wasConfigured = false,
                message = urlValidationError
            )
        }

        var succeeded = 0
        var failed = 0
        var permanentFailed = 0
        var conflicts = 0
        var skipped = 0
        var concurrentlyChanged = 0
        var linkedCounts = LinkedEntityUpdateCounts()

        val actionable = syncQueueDao.getActionableItemsOnce(
            limit = 50,
            maxRetries = SyncPolicy.MAX_AUTO_RETRIES
        )
        for (item in actionable) {
            if (!SyncPolicy.shouldAutoRetry(item.syncStatus, item.retryCount)) {
                skipped++
                continue
            }

            val now = System.currentTimeMillis()
            val claimedRows = syncQueueDao.claimQueueItemForUpload(
                queueId = item.queueId,
                expectedStatus = item.syncStatus,
                expectedRetryCount = item.retryCount,
                maxRetries = SyncPolicy.MAX_AUTO_RETRIES,
                updatedAt = now
            )
            if (claimedRows != 1) {
                concurrentlyChanged++
                skipped++
                continue
            }

            val outcome = processQueueItem(baseUrl, installationId, item, now)
            when (outcome) {
                is SyncHttpOutcome.Success -> {
                    val finished = System.currentTimeMillis()
                    val linkedOutcome = database.withTransaction {
                        val updatedRows = syncQueueDao.finalizeUploadingQueueItem(
                            queueId = item.queueId,
                            expectedRetryCount = item.retryCount,
                            newStatus = SyncStatus.UPLOADED,
                            newRetryCount = item.retryCount,
                            lastError = null,
                            updatedAt = finished
                        )
                        if (updatedRows != 1) return@withTransaction null
                        updateLinkedEntitySyncStatus(
                            entityType = item.entityType,
                            entityId = item.entityId,
                            newStatus = SyncStatus.UPLOADED,
                            remoteRef = outcome.remoteRef,
                            now = finished
                        )
                    }
                    if (linkedOutcome == null) {
                        concurrentlyChanged++
                        skipped++
                    } else {
                        succeeded++
                        linkedCounts = linkedCounts.record(linkedOutcome)
                    }
                }
                is SyncHttpOutcome.Conflict -> {
                    val finished = System.currentTimeMillis()
                    val linkedOutcome = database.withTransaction {
                        val updatedRows = syncQueueDao.finalizeUploadingQueueItem(
                            queueId = item.queueId,
                            expectedRetryCount = item.retryCount,
                            newStatus = SyncStatus.CONFLICT,
                            newRetryCount = item.retryCount,
                            lastError = outcome.arabicMessage,
                            updatedAt = finished
                        )
                        if (updatedRows != 1) return@withTransaction null
                        val outcomeForLinked = updateLinkedEntitySyncStatus(
                            entityType = item.entityType,
                            entityId = item.entityId,
                            newStatus = SyncStatus.CONFLICT,
                            remoteRef = null,
                            now = finished
                        )
                        auditLogDao.insertAuditLog(
                            AuditLogEntity(
                                auditId = UuidGenerator.generateUuidV7(),
                                entityType = item.entityType,
                                entityId = item.entityId,
                                action = "SYNC_CONFLICT",
                                actorName = prefs.representativeName.ifBlank { "النظام المحلي" },
                                actorRole = prefs.role,
                                installationId = installationId,
                                detailsJson = json.encodeToString(
                                    mapOf("queueId" to item.queueId, "error" to outcome.arabicMessage)
                                ),
                                createdAt = finished
                            )
                        )
                        outcomeForLinked
                    }
                    if (linkedOutcome == null) {
                        concurrentlyChanged++
                        skipped++
                    } else {
                        conflicts++
                        linkedCounts = linkedCounts.record(linkedOutcome)
                    }
                }
                is SyncHttpOutcome.RetryableError -> {
                    val finished = System.currentTimeMillis()
                    val linkedOutcome = database.withTransaction {
                        val updatedRows = syncQueueDao.finalizeUploadingQueueItem(
                            queueId = item.queueId,
                            expectedRetryCount = item.retryCount,
                            newStatus = SyncStatus.FAILED,
                            newRetryCount = item.retryCount + 1,
                            lastError = outcome.arabicMessage,
                            updatedAt = finished
                        )
                        if (updatedRows != 1) return@withTransaction null
                        updateLinkedEntitySyncStatus(
                            entityType = item.entityType,
                            entityId = item.entityId,
                            newStatus = SyncStatus.FAILED,
                            remoteRef = null,
                            now = finished
                        )
                    }
                    if (linkedOutcome == null) {
                        concurrentlyChanged++
                        skipped++
                    } else {
                        failed++
                        linkedCounts = linkedCounts.record(linkedOutcome)
                    }
                }
                is SyncHttpOutcome.PermanentError -> {
                    val finished = System.currentTimeMillis()
                    val linkedOutcome = database.withTransaction {
                        val updatedRows = syncQueueDao.finalizeUploadingQueueItem(
                            queueId = item.queueId,
                            expectedRetryCount = item.retryCount,
                            newStatus = SyncStatus.FAILED,
                            newRetryCount = SyncPolicy.MAX_AUTO_RETRIES,
                            lastError = outcome.arabicMessage,
                            updatedAt = finished
                        )
                        if (updatedRows != 1) return@withTransaction null
                        updateLinkedEntitySyncStatus(
                            entityType = item.entityType,
                            entityId = item.entityId,
                            newStatus = SyncStatus.FAILED,
                            remoteRef = null,
                            now = finished
                        )
                    }
                    if (linkedOutcome == null) {
                        concurrentlyChanged++
                        skipped++
                    } else {
                        failed++
                        permanentFailed++
                        linkedCounts = linkedCounts.record(linkedOutcome)
                    }
                }
            }
        }

        // Pull verified read-only expert reviews, diagnoses, and requests from the central server
        var pulledDx = 0
        var pulledReviews = 0
        var pulledRequests = 0
        var pullTime: Long? = null

        val pullResult = apiClient.pullExpertReviews(
            baseUrl = baseUrl,
            installationId = installationId,
            sinceEpochMs = prefs.lastServerPullAtEpochMs
        )
        pullResult.onSuccess { response ->
            pullTime = response.serverTimeEpochMs
            database.withTransaction {
                response.diagnoses.forEach { dto ->
                    if (farmDao.getFarmByIdOnce(dto.farmId) != null &&
                        visitDao.getVisitByIdOnce(dto.visitId) != null
                    ) {
                        diagnosisDao.upsertFromServerSync(dto.toEntity())
                        pulledDx++
                    }
                }
                response.expertReviews.forEach { dto ->
                    if (farmDao.getFarmByIdOnce(dto.farmId) != null &&
                        visitDao.getVisitByIdOnce(dto.visitId) != null
                    ) {
                        expertReviewDao.upsertFromServerSync(dto.toEntity())
                        pulledReviews++
                    }
                }
                response.reviewRequests.forEach { dto ->
                    if (farmDao.getFarmByIdOnce(dto.farmId) != null &&
                        visitDao.getVisitByIdOnce(dto.visitId) != null
                    ) {
                        reviewRequestDao.upsertFromServerSync(dto.toEntity())
                        pulledRequests++
                    }
                }
            }
        }

        val finishedAt = System.currentTimeMillis()
        preferencesDataStore.recordSyncTimestamp(
            syncCompletedAtEpochMs = finishedAt,
            serverPullAtEpochMs = pullTime
        )

        val summaryMessage = buildString {
            append("تمت المزامنة: رُفع $succeeded عنصر")
            if (failed > 0) append("، فشل $failed")
            if (permanentFailed > 0) append(" ($permanentFailed متوقف نهائياً)")
            if (conflicts > 0) append("، تعارض $conflicts")
            if (pulledDx > 0 || pulledRequests > 0 || pulledReviews > 0) {
                append("، ووصل من الخبير ($pulledDx تشخيص، $pulledReviews مراجعة، $pulledRequests طلب)")
            }
            if (linkedCounts.guardedProtectedCount > 0) {
                append("، حُمي ${linkedCounts.guardedProtectedCount} سجل وسائط مرفوع من تغيير الحالة")
            }
            if (linkedCounts.missingCount > 0) {
                append("، لم يُعثر على ${linkedCounts.missingCount} سجل مرتبط محلياً")
            }
            if (concurrentlyChanged > 0) {
                append("، وتُخطّي $concurrentlyChanged عنصر لتغيّر حالته أثناء المزامنة")
            }
            if (pullResult.isFailure) {
                append(" — تعذر جلب تحديثات الخبير حالياً")
            }
        }

        return SyncRunReport(
            succeededCount = succeeded,
            failedCount = failed,
            permanentFailedCount = permanentFailed,
            conflictCount = conflicts,
            skippedCount = skipped,
            pulledDiagnosesCount = pulledDx,
            pulledReviewsCount = pulledReviews,
            pulledRequestsCount = pulledRequests,
            message = summaryMessage,
            wasConfigured = true,
            completedAtEpochMs = finishedAt
        )
    }

    private suspend fun processQueueItem(
        baseUrl: String,
        installationId: String,
        item: SyncQueueEntity,
        now: Long
    ): SyncHttpOutcome {
        return when (item.entityType) {
            "VISIT_PHOTO" -> {
                val photo = visitPhotoDao.getPhotoByIdOnce(item.entityId)
                    ?: return SyncHttpOutcome.PermanentError("تعذر العثور على سجل صورة الزيارة", 0)
                val uploadFile = pickPreferredUploadFile(photo.compressedFilePath, photo.localFilePath)
                val contentSha256 = resolveUploadSha256(uploadFile, photo.localFilePath, photo.sha256Checksum)
                apiClient.uploadMediaFile(
                    baseUrl = baseUrl,
                    entityType = item.entityType,
                    entityId = photo.photoId,
                    queueId = item.queueId,
                    installationId = installationId,
                    file = uploadFile,
                    sha256Checksum = contentSha256,
                    originalSha256Checksum = photo.sha256Checksum
                )
            }
            "ATTACHMENT" -> {
                val attachment = attachmentDao.getAttachmentByIdOnce(item.entityId)
                    ?: return SyncHttpOutcome.PermanentError("تعذر العثور على سجل المرفق الإضافي", 0)
                val uploadFile = pickPreferredUploadFile(attachment.compressedFilePath, attachment.localFilePath)
                val contentSha256 = resolveUploadSha256(uploadFile, attachment.localFilePath, attachment.sha256Checksum)
                apiClient.uploadMediaFile(
                    baseUrl = baseUrl,
                    entityType = item.entityType,
                    entityId = attachment.attachmentId,
                    queueId = item.queueId,
                    installationId = installationId,
                    file = uploadFile,
                    sha256Checksum = contentSha256,
                    mimeType = attachment.mimeType,
                    originalSha256Checksum = attachment.sha256Checksum
                )
            }
            "FOLLOWUP_PHOTO" -> {
                val photo = followUpPhotoDao.getPhotoByIdOnce(item.entityId)
                    ?: return SyncHttpOutcome.PermanentError("تعذر العثور على سجل صورة المتابعة", 0)
                val uploadFile = pickPreferredUploadFile(photo.compressedFilePath, photo.localFilePath)
                val contentSha256 = resolveUploadSha256(uploadFile, photo.localFilePath, photo.sha256Checksum)
                apiClient.uploadMediaFile(
                    baseUrl = baseUrl,
                    entityType = item.entityType,
                    entityId = photo.photoId,
                    queueId = item.queueId,
                    installationId = installationId,
                    file = uploadFile,
                    sha256Checksum = contentSha256,
                    originalSha256Checksum = photo.sha256Checksum
                )
            }
            else -> {
                apiClient.pushEntity(
                    baseUrl = baseUrl,
                    envelope = SyncPushEnvelope(
                        queueId = item.queueId,
                        entityType = item.entityType,
                        entityId = item.entityId,
                        operation = item.operation,
                        installationId = installationId,
                        payloadJson = item.payloadJson,
                        sentAtEpochMs = now
                    )
                )
            }
        }
    }

    private fun pickPreferredUploadFile(compressedPath: String?, originalPath: String): File {
        if (!compressedPath.isNullOrBlank()) {
            val comp = File(compressedPath)
            if (comp.exists() && comp.length() > 0L) return comp
        }
        return File(originalPath)
    }

    private fun resolveUploadSha256(
        uploadFile: File,
        originalPath: String,
        originalSha256: String
    ): String {
        if (uploadFile.absolutePath == File(originalPath).absolutePath) {
            return originalSha256
        }
        if (!uploadFile.exists() || uploadFile.length() <= 0L) {
            return originalSha256
        }
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(uploadFile).use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { String.format(Locale.US, "%02x", it) }
        }.getOrDefault(originalSha256)
    }

    private suspend fun updateLinkedEntitySyncStatus(
        entityType: String,
        entityId: String,
        newStatus: SyncStatus,
        remoteRef: String?,
        now: Long
    ): LinkedEntityUpdateOutcome {
        return when (entityType) {
            "FARM" -> {
                if (farmDao.getFarmByIdOnce(entityId) == null) {
                    LinkedEntityUpdateOutcome.MISSING
                } else {
                    farmDao.updateSyncStatus(entityId, newStatus, now)
                    LinkedEntityUpdateOutcome.UPDATED
                }
            }
            "FARM_BOUNDARY" -> {
                farmBoundaryDao.updateSyncStatus(entityId, newStatus, now)
                LinkedEntityUpdateOutcome.UNVERIFIED_NON_MEDIA
            }
            "AFFECTED_AREA" -> {
                affectedAreaDao.updateSyncStatus(entityId, newStatus, now)
                LinkedEntityUpdateOutcome.UNVERIFIED_NON_MEDIA
            }
            "VISIT" -> {
                if (visitDao.getVisitByIdOnce(entityId) == null) {
                    LinkedEntityUpdateOutcome.MISSING
                } else {
                    visitDao.updateSyncStatus(entityId, newStatus, now)
                    LinkedEntityUpdateOutcome.UPDATED
                }
            }
            "VISIT_SYMPTOM" -> {
                visitSymptomDao.updateSyncStatus(entityId, newStatus, now)
                LinkedEntityUpdateOutcome.UNVERIFIED_NON_MEDIA
            }
            "TREATMENT" -> {
                if (treatmentDao.getTreatmentByIdOnce(entityId) == null) {
                    LinkedEntityUpdateOutcome.MISSING
                } else {
                    treatmentDao.updateSyncStatus(entityId, newStatus, now)
                    LinkedEntityUpdateOutcome.UPDATED
                }
            }
            "TREATMENT_FOLLOWUP" -> {
                if (treatmentFollowUpDao.getFollowUpByIdOnce(entityId) == null) {
                    LinkedEntityUpdateOutcome.MISSING
                } else {
                    treatmentFollowUpDao.updateSyncStatus(entityId, newStatus, now)
                    LinkedEntityUpdateOutcome.UPDATED
                }
            }
            "VISIT_PHOTO" -> {
                if (newStatus == SyncStatus.UPLOADED) {
                    val photo = visitPhotoDao.getPhotoByIdOnce(entityId)
                        ?: return LinkedEntityUpdateOutcome.MISSING
                    visitPhotoDao.updatePhoto(
                        photo.copy(
                            uploadStatus = SyncStatus.UPLOADED,
                            remoteFileRef = SyncPolicy.resolveRemoteFileRef(
                                existingRef = photo.remoteFileRef,
                                incomingRef = remoteRef
                            ),
                            updatedAt = now
                        )
                    )
                    LinkedEntityUpdateOutcome.UPDATED
                } else {
                    val rows = visitPhotoDao.updateUploadStatus(entityId, newStatus, now)
                    val exists = if (rows == 0) visitPhotoDao.getPhotoByIdOnce(entityId) != null else true
                    SyncPolicy.classifyMediaStatusUpdateResult(
                        affectedRows = rows,
                        recordExistsAfterAttempt = exists
                    )
                }
            }
            "ATTACHMENT" -> {
                if (newStatus == SyncStatus.UPLOADED) {
                    val attachment = attachmentDao.getAttachmentByIdOnce(entityId)
                        ?: return LinkedEntityUpdateOutcome.MISSING
                    attachmentDao.updateAttachment(
                        attachment.copy(
                            uploadStatus = SyncStatus.UPLOADED,
                            remoteFileRef = SyncPolicy.resolveRemoteFileRef(
                                existingRef = attachment.remoteFileRef,
                                incomingRef = remoteRef
                            ),
                            updatedAt = now
                        )
                    )
                    LinkedEntityUpdateOutcome.UPDATED
                } else {
                    val rows = attachmentDao.updateUploadStatus(entityId, newStatus, now)
                    val exists = if (rows == 0) attachmentDao.getAttachmentByIdOnce(entityId) != null else true
                    SyncPolicy.classifyMediaStatusUpdateResult(
                        affectedRows = rows,
                        recordExistsAfterAttempt = exists
                    )
                }
            }
            "FOLLOWUP_PHOTO" -> {
                if (newStatus == SyncStatus.UPLOADED) {
                    val photo = followUpPhotoDao.getPhotoByIdOnce(entityId)
                        ?: return LinkedEntityUpdateOutcome.MISSING
                    followUpPhotoDao.updatePhoto(
                        photo.copy(
                            uploadStatus = SyncStatus.UPLOADED,
                            remoteFileRef = SyncPolicy.resolveRemoteFileRef(
                                existingRef = photo.remoteFileRef,
                                incomingRef = remoteRef
                            ),
                            updatedAt = now
                        )
                    )
                    LinkedEntityUpdateOutcome.UPDATED
                } else {
                    val rows = followUpPhotoDao.updateUploadStatus(entityId, newStatus, now)
                    val exists = if (rows == 0) followUpPhotoDao.getPhotoByIdOnce(entityId) != null else true
                    SyncPolicy.classifyMediaStatusUpdateResult(
                        affectedRows = rows,
                        recordExistsAfterAttempt = exists
                    )
                }
            }
            "REVIEW_REQUEST" -> {
                if (reviewRequestDao.getRequestByIdOnce(entityId) == null) {
                    LinkedEntityUpdateOutcome.MISSING
                } else {
                    reviewRequestDao.updateSyncStatus(entityId, newStatus, now)
                    LinkedEntityUpdateOutcome.UPDATED
                }
            }
            "REVIEW_REQUEST_RESPONSE" -> {
                val request = reviewRequestDao.getRequestByIdOnce(entityId)
                    ?: return LinkedEntityUpdateOutcome.MISSING
                if (newStatus == SyncStatus.UPLOADED) {
                    reviewRequestDao.updateRequest(
                        request.copy(
                            status = ReviewRequestStatus.SENT_TO_EXPERT,
                            syncStatus = SyncStatus.UPLOADED,
                            updatedAt = now
                        )
                    )
                } else {
                    reviewRequestDao.updateSyncStatus(entityId, newStatus, now)
                }
                LinkedEntityUpdateOutcome.UPDATED
            }
            else -> LinkedEntityUpdateOutcome.MISSING
        }
    }

    private fun ServerDiagnosisDto.toEntity(): DiagnosisEntity = DiagnosisEntity(
        diagnosisId = diagnosisId,
        farmId = farmId,
        visitId = visitId,
        diagnosisStatus = parseEnum(diagnosisStatus, DiagnosisStatus.UNEXAMINED),
        diseaseOrStressName = diseaseOrStressName,
        conditionCategory = parseEnum(conditionCategory, ConditionCategory.UNKNOWN),
        expertName = expertName,
        expertExaminedAt = expertExaminedAtEpochMs,
        diagnosisConfirmedAt = diagnosisConfirmedAtEpochMs,
        diagnosisMethod = parseEnum(diagnosisMethod, DiagnosisMethod.UNKNOWN),
        confidenceLevel = parseEnum(confidenceLevel, ConfidenceLevel.UNKNOWN),
        expertNotes = expertNotes,
        installationId = installationId,
        createdAt = createdAtEpochMs,
        updatedAt = updatedAtEpochMs,
        createdBy = createdBy,
        updatedBy = updatedBy,
        syncStatus = SyncStatus.UPLOADED
    )

    private fun ServerExpertReviewDto.toEntity(): ExpertReviewEntity = ExpertReviewEntity(
        reviewId = reviewId,
        farmId = farmId,
        visitId = visitId,
        workflowStatus = parseEnum(workflowStatus, ExpertReviewWorkflowStatus.PENDING_EXPERT_REVIEW),
        expertName = expertName,
        reviewedAt = reviewedAtEpochMs,
        summaryNotes = summaryNotes,
        installationId = installationId,
        createdAt = createdAtEpochMs,
        updatedAt = updatedAtEpochMs,
        createdBy = createdBy,
        updatedBy = updatedBy,
        syncStatus = SyncStatus.UPLOADED
    )

    private fun ServerReviewRequestDto.toEntity(): ReviewRequestEntity = ReviewRequestEntity(
        requestId = requestId,
        requestNumber = requestNumber,
        farmId = farmId,
        visitId = visitId,
        expertName = expertName,
        requestedAt = requestedAtEpochMs,
        requestedDetails = requestedDetails,
        status = parseEnum(status, ReviewRequestStatus.OPEN_AWAITING_REP),
        repResponseText = repResponseText,
        respondedAt = respondedAtEpochMs,
        respondedBy = respondedBy,
        installationId = installationId,
        createdAt = createdAtEpochMs,
        updatedAt = updatedAtEpochMs,
        createdBy = createdBy,
        updatedBy = updatedBy,
        syncStatus = SyncStatus.UPLOADED
    )

    private inline fun <reified T : Enum<T>> parseEnum(raw: String, fallback: T): T {
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
