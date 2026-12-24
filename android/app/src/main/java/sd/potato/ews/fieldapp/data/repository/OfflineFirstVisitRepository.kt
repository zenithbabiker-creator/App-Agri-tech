package sd.potato.ews.fieldapp.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import sd.potato.ews.fieldapp.core.id.UuidGenerator
import sd.potato.ews.fieldapp.core.media.PhotoStorageManager
import sd.potato.ews.fieldapp.data.local.AppDatabase
import sd.potato.ews.fieldapp.data.local.entity.AuditLogEntity
import sd.potato.ews.fieldapp.data.local.entity.SyncQueueEntity
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.data.mapper.toEntity
import sd.potato.ews.fieldapp.data.mapper.toSyncPayload
import sd.potato.ews.fieldapp.domain.model.ExpertReviewWorkflowStatus
import sd.potato.ews.fieldapp.domain.model.FarmVisitsSummary
import sd.potato.ews.fieldapp.domain.model.PhotoSlotType
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.UserRole
import sd.potato.ews.fieldapp.domain.model.Visit
import sd.potato.ews.fieldapp.domain.model.VisitDraft
import sd.potato.ews.fieldapp.domain.model.VisitPhoto
import sd.potato.ews.fieldapp.domain.model.VisitRules
import sd.potato.ews.fieldapp.domain.model.VisitSymptom
import sd.potato.ews.fieldapp.domain.model.VisitSymptomDraft
import sd.potato.ews.fieldapp.domain.repository.VisitRepository

/**
 * Offline-first implementation managing immutable-ID visits, symptom entries,
 * and standardized 6-slot photos with non-destructive replacement & safe deletion.
 */
class OfflineFirstVisitRepository(
    private val database: AppDatabase,
    private val photoStorageManager: PhotoStorageManager,
    private val json: Json = Json { encodeDefaults = true }
) : VisitRepository {

    private val farmDao = database.farmDao()
    private val visitDao = database.visitDao()
    private val symptomDao = database.visitSymptomDao()
    private val photoDao = database.visitPhotoDao()
    private val auditLogDao = database.auditLogDao()
    private val syncQueueDao = database.syncQueueDao()

    override fun observeVisitsForFarm(farmId: String): Flow<List<Visit>> {
        return visitDao.observeVisitsForFarm(farmId).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeVisitById(visitId: String): Flow<Visit?> {
        return visitDao.observeVisitById(visitId).map { it?.toDomain() }
    }

    override fun observeVisitsSummaryForFarm(farmId: String): Flow<FarmVisitsSummary> {
        return combine(
            visitDao.observeCountForFarm(farmId),
            photoDao.observeActivePhotoCountForFarm(farmId),
            visitDao.observeLatestVisitAtForFarm(farmId)
        ) { visitCount, photoCount, latestVisitAt ->
            FarmVisitsSummary(
                visitCount = visitCount,
                totalActivePhotos = photoCount,
                latestVisitAtEpochMs = latestVisitAt
            )
        }
    }

    override fun observeSymptomsForVisit(visitId: String): Flow<List<VisitSymptom>> {
        return symptomDao.observeSymptomsForVisit(visitId).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeActivePhotosForVisit(visitId: String): Flow<List<VisitPhoto>> {
        return photoDao.observeActivePhotosForVisit(visitId).map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun saveVisit(
        draft: VisitDraft,
        representativeName: String,
        installationId: String
    ): Result<Visit> = runCatching {
        require(representativeName.isNotBlank()) { "يرجى تحديد اسم المندوب الزراعي أولاً" }
        require(installationId.isNotBlank()) { "معرف التثبيت المحلي غير متوفر" }
        val dateError = VisitRules.validateVisitDates(
            visitedAtEpochMs = draft.visitedAtEpochMs,
            firstSymptomObservedAtEpochMs = draft.firstSymptomObservedAtEpochMs
        )
        require(dateError == null) { dateError ?: "تواريخ الزيارة غير صالحة" }

        val now = System.currentTimeMillis()
        val actor = representativeName.trim()
        val existing = draft.existingVisitId?.let { visitDao.getVisitByIdOnce(it) }

        val workflowStatus = if (draft.markReadyForExpert) {
            ExpertReviewWorkflowStatus.READY_TO_SEND
        } else {
            existing?.expertReviewStatus ?: ExpertReviewWorkflowStatus.LOCAL_DRAFT
        }

        val syncStatus = if (draft.markReadyForExpert) {
            SyncStatus.PENDING_UPLOAD
        } else {
            SyncStatus.LOCAL_ONLY
        }

        val visit = if (existing == null) {
            Visit(
                visitId = UuidGenerator.generateUuidV7(now),
                farmId = draft.farmId,
                visitedAtEpochMs = draft.visitedAtEpochMs,
                recordedByName = actor,
                latitude = draft.latitude,
                longitude = draft.longitude,
                gpsAccuracyMeters = draft.gpsAccuracyMeters,
                locationQuality = if (draft.latitude != null && draft.longitude != null) draft.locationQuality else null,
                locationCapturedAtEpochMs = if (draft.latitude != null && draft.longitude != null) {
                    draft.locationCapturedAtEpochMs ?: now
                } else null,
                growthStage = draft.growthStage,
                symptomStatus = draft.symptomStatus,
                symptomSeverity = draft.symptomSeverity,
                firstSymptomObservedAtEpochMs = draft.firstSymptomObservedAtEpochMs,
                notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
                expertReviewStatus = workflowStatus,
                installationId = installationId,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                createdBy = actor,
                updatedBy = actor,
                syncStatus = syncStatus
            )
        } else {
            // Strictly preserve immutable visitId, farmId, and original registration timestamps
            existing.toDomain().copy(
                visitedAtEpochMs = draft.visitedAtEpochMs,
                latitude = draft.latitude,
                longitude = draft.longitude,
                gpsAccuracyMeters = draft.gpsAccuracyMeters,
                locationQuality = if (draft.latitude != null && draft.longitude != null) draft.locationQuality else null,
                locationCapturedAtEpochMs = if (draft.latitude != null && draft.longitude != null) {
                    draft.locationCapturedAtEpochMs ?: existing.locationCapturedAt ?: now
                } else null,
                growthStage = draft.growthStage,
                symptomStatus = draft.symptomStatus,
                symptomSeverity = draft.symptomSeverity,
                firstSymptomObservedAtEpochMs = draft.firstSymptomObservedAtEpochMs,
                notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
                expertReviewStatus = workflowStatus,
                updatedAtEpochMs = now,
                updatedBy = actor,
                syncStatus = syncStatus
            )
        }

        database.withTransaction {
            requireNotNull(farmDao.getFarmByIdOnce(draft.farmId)) {
                "تعذر العثور على المزرعة المرتبطة بهذه الزيارة"
            }

            if (existing == null) {
                visitDao.insertVisit(visit.toEntity())
            } else {
                visitDao.updateVisit(visit.toEntity())
            }

            val operation = if (existing == null) "CREATE_VISIT" else "UPDATE_VISIT"
            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "VISIT",
                    entityId = visit.farmId,
                    action = operation,
                    actorName = actor,
                    actorRole = UserRole.FIELD_REPRESENTATIVE,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "visitId" to visit.visitId,
                            "symptomStatus" to visit.symptomStatus.name,
                            "workflowStatus" to visit.expertReviewStatus.name
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "VISIT",
                    entityId = visit.visitId,
                    operation = operation,
                    payloadJson = json.encodeToString(visit.toSyncPayload()),
                    syncStatus = if (draft.markReadyForExpert) SyncStatus.PENDING_UPLOAD else SyncStatus.LOCAL_ONLY,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        visit
    }

    override suspend fun addSymptomObservation(
        draft: VisitSymptomDraft,
        representativeName: String,
        installationId: String
    ): Result<VisitSymptom> = runCatching {
        require(draft.description.isNotBlank()) { "يرجى إدخال وصف العرض الميداني" }
        require(representativeName.isNotBlank()) { "يرجى تحديد اسم المندوب الزراعي" }

        val now = System.currentTimeMillis()
        val actor = representativeName.trim()
        val symptom = VisitSymptom(
            symptomId = UuidGenerator.generateUuidV7(now),
            farmId = draft.farmId,
            visitId = draft.visitId,
            category = draft.category,
            description = draft.description.trim(),
            affectedPart = draft.affectedPart?.trim()?.takeIf { it.isNotEmpty() },
            notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
            installationId = installationId,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            createdBy = actor,
            updatedBy = actor,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )

        database.withTransaction {
            requireNotNull(visitDao.getVisitByIdOnce(draft.visitId)) {
                "تعذر العثور على الزيارة المرتبطة بهذا العرض"
            }
            symptomDao.insertSymptom(symptom.toEntity())

            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "VISIT_SYMPTOM",
                    entityId = draft.farmId,
                    action = "ADD_SYMPTOM",
                    actorName = actor,
                    actorRole = UserRole.FIELD_REPRESENTATIVE,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "visitId" to draft.visitId,
                            "symptomId" to symptom.symptomId,
                            "category" to symptom.category.name
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "VISIT_SYMPTOM",
                    entityId = symptom.symptomId,
                    operation = "CREATE_VISIT_SYMPTOM",
                    payloadJson = json.encodeToString(symptom.toSyncPayload()),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        symptom
    }

    override suspend fun attachCapturedPhoto(
        farmId: String,
        visitId: String,
        slotType: PhotoSlotType,
        originalFilePath: String,
        compressedFilePath: String?,
        fileSizeBytes: Long,
        sha256Checksum: String,
        latitude: Double?,
        longitude: Double?,
        gpsAccuracyMeters: Float?,
        notes: String?,
        representativeName: String,
        installationId: String
    ): Result<VisitPhoto> = runCatching {
        require(representativeName.isNotBlank()) { "يرجى تحديد اسم المندوب الزراعي" }
        val now = System.currentTimeMillis()
        val actor = representativeName.trim()
        val photoId = UuidGenerator.generateUuidV7(now)

        val newPhoto = VisitPhoto(
            photoId = photoId,
            farmId = farmId,
            visitId = visitId,
            slotType = slotType,
            localFilePath = originalFilePath,
            compressedFilePath = compressedFilePath,
            fileSizeBytes = fileSizeBytes,
            sha256Checksum = sha256Checksum,
            capturedAtEpochMs = now,
            latitude = latitude,
            longitude = longitude,
            gpsAccuracyMeters = gpsAccuracyMeters,
            notes = notes?.trim()?.takeIf { it.isNotEmpty() },
            capturedBy = actor,
            uploadStatus = SyncStatus.PENDING_UPLOAD,
            remoteFileRef = null,
            isActive = true,
            installationId = installationId,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            createdBy = actor,
            updatedBy = actor
        )

        database.withTransaction {
            requireNotNull(visitDao.getVisitByIdOnce(visitId)) {
                "تعذر العثور على الزيارة المرتبطة بالصورة"
            }

            // Keep previously captured original file intact (mark inactive instead of deleting!)
            val previousActive = photoDao.getActivePhotoForSlotOnce(visitId, slotType)
            if (previousActive != null) {
                photoDao.updatePhoto(
                    previousActive.copy(
                        isActive = false,
                        updatedAt = now,
                        updatedBy = actor
                    )
                )
            } else {
                val activeCount = photoDao.countActivePhotosForVisitOnce(visitId)
                require(activeCount < VisitRules.MAX_PHOTOS_PER_VISIT) {
                    "تم الوصول للحد الأقصى (6 صور) لهذه الزيارة"
                }
            }

            photoDao.insertPhoto(newPhoto.toEntity())

            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "VISIT_PHOTO",
                    entityId = farmId,
                    action = if (previousActive == null) "CAPTURE_PHOTO" else "RETAKE_PHOTO",
                    actorName = actor,
                    actorRole = UserRole.FIELD_REPRESENTATIVE,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "visitId" to visitId,
                            "photoId" to photoId,
                            "slotType" to slotType.name,
                            "sha256" to sha256Checksum
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "VISIT_PHOTO",
                    entityId = photoId,
                    operation = "UPLOAD_VISIT_PHOTO",
                    payloadJson = json.encodeToString(newPhoto.toSyncPayload()),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        newPhoto
    }

    override suspend fun deleteLocalPhotoBeforeUpload(
        photoId: String,
        representativeName: String,
        installationId: String
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val actor = representativeName.trim().ifBlank { "غير محدد" }

        val target = requireNotNull(photoDao.getPhotoByIdOnce(photoId)) {
            "تعذر العثور على الصورة المطلوبة"
        }

        require(VisitRules.canDeleteLocalPhoto(target.uploadStatus, target.remoteFileRef)) {
            "لا يمكن حذف الصورة الأصلية بعد بدء أو إتمام رفعها إلى الخادم"
        }

        database.withTransaction {
            photoDao.updatePhoto(
                target.copy(
                    isActive = false,
                    updatedAt = now,
                    updatedBy = actor
                )
            )

            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "VISIT_PHOTO",
                    entityId = target.farmId,
                    action = "DELETE_LOCAL_PHOTO_BEFORE_UPLOAD",
                    actorName = actor,
                    actorRole = UserRole.FIELD_REPRESENTATIVE,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "visitId" to target.visitId,
                            "photoId" to target.photoId,
                            "slotType" to target.slotType.name
                        )
                    ),
                    createdAt = now
                )
            )
        }

        // Only remove local file after DB marks it inactive and we verified it was never uploaded
        photoStorageManager.deleteFileSafely(target.compressedFilePath)
        photoStorageManager.deleteFileSafely(target.localFilePath)
    }
}
