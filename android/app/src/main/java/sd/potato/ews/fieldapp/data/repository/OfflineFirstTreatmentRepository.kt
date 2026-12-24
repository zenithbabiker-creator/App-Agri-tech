package sd.potato.ews.fieldapp.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import sd.potato.ews.fieldapp.core.id.UuidGenerator
import sd.potato.ews.fieldapp.data.local.AppDatabase
import sd.potato.ews.fieldapp.data.local.entity.AuditLogEntity
import sd.potato.ews.fieldapp.data.local.entity.SyncQueueEntity
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.data.mapper.toEntity
import sd.potato.ews.fieldapp.data.mapper.toSyncPayload
import sd.potato.ews.fieldapp.domain.model.FarmTreatmentsSummary
import sd.potato.ews.fieldapp.domain.model.FollowUpPhoto
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.Treatment
import sd.potato.ews.fieldapp.domain.model.TreatmentDraft
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUp
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUpDraft
import sd.potato.ews.fieldapp.domain.model.TreatmentRules
import sd.potato.ews.fieldapp.domain.model.UserRole
import sd.potato.ews.fieldapp.domain.repository.TreatmentRepository

class OfflineFirstTreatmentRepository(
    private val database: AppDatabase,
    private val json: Json = Json { encodeDefaults = true }
) : TreatmentRepository {

    private val farmDao = database.farmDao()
    private val visitDao = database.visitDao()
    private val treatmentDao = database.treatmentDao()
    private val followUpDao = database.treatmentFollowUpDao()
    private val followUpPhotoDao = database.followUpPhotoDao()
    private val auditLogDao = database.auditLogDao()
    private val syncQueueDao = database.syncQueueDao()

    override fun observeTreatmentsForFarm(farmId: String): Flow<List<Treatment>> {
        return treatmentDao.observeTreatmentsForFarm(farmId).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeTreatmentsForVisit(visitId: String): Flow<List<Treatment>> {
        return treatmentDao.observeTreatmentsForVisit(visitId).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeTreatmentById(treatmentId: String): Flow<Treatment?> {
        return treatmentDao.observeTreatmentById(treatmentId).map { it?.toDomain() }
    }

    override fun observeTreatmentsSummaryForFarm(farmId: String): Flow<FarmTreatmentsSummary> {
        return combine(
            treatmentDao.observeCountForFarm(farmId),
            followUpDao.observeCountForFarm(farmId),
            treatmentDao.observeLatestAppliedAtForFarm(farmId)
        ) { treatmentCount, followUpCount, latestAppliedAt ->
            FarmTreatmentsSummary(
                treatmentCount = treatmentCount,
                followUpCount = followUpCount,
                latestAppliedAtEpochMs = latestAppliedAt
            )
        }
    }

    override fun observeFollowUpsForTreatment(treatmentId: String): Flow<List<TreatmentFollowUp>> {
        return followUpDao.observeFollowUpsForTreatment(treatmentId).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeFollowUpPhotosForTreatment(treatmentId: String): Flow<List<FollowUpPhoto>> {
        return followUpPhotoDao.observePhotosForTreatment(treatmentId).map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun saveTreatment(
        draft: TreatmentDraft,
        representativeName: String,
        installationId: String
    ): Result<Treatment> = runCatching {
        require(representativeName.isNotBlank()) { "يرجى تحديد اسم المندوب الزراعي أولاً" }
        require(installationId.isNotBlank()) { "معرف التثبيت المحلي غير متوفر" }

        val linkedVisit = draft.visitId?.takeIf { it.isNotBlank() }?.let { visitDao.getVisitByIdOnce(it) }
        val validationError = TreatmentRules.validateTreatmentDraft(
            draft = draft,
            linkedVisitAtEpochMs = linkedVisit?.visitedAt
        )
        require(validationError == null) { validationError ?: "بيانات العلاج غير صالحة" }

        val now = System.currentTimeMillis()
        val actor = representativeName.trim()
        val existing = draft.existingTreatmentId?.let { treatmentDao.getTreatmentByIdOnce(it) }

        val treatment = if (existing == null) {
            Treatment(
                treatmentId = UuidGenerator.generateUuidV7(now),
                farmId = draft.farmId,
                visitId = draft.visitId?.takeIf { it.isNotBlank() },
                diagnosisId = draft.diagnosisId?.takeIf { it.isNotBlank() },
                treatmentType = draft.treatmentType,
                status = draft.status,
                source = draft.source,
                productName = draft.productName?.trim()?.takeIf { it.isNotEmpty() },
                activeIngredient = draft.activeIngredient?.trim()?.takeIf { it.isNotEmpty() },
                dosage = draft.dosage,
                dosageUnit = draft.dosageUnit?.trim()?.takeIf { it.isNotEmpty() },
                applicationMethod = draft.applicationMethod?.trim()?.takeIf { it.isNotEmpty() },
                waterVolumeLiters = draft.waterVolumeLiters,
                targetAreaDescription = draft.targetAreaDescription?.trim()?.takeIf { it.isNotEmpty() },
                appliedByName = draft.appliedByName?.trim()?.takeIf { it.isNotEmpty() },
                costSdg = draft.costSdg,
                weatherCondition = draft.weatherCondition?.trim()?.takeIf { it.isNotEmpty() },
                plannedAtEpochMs = draft.plannedAtEpochMs,
                appliedAtEpochMs = draft.appliedAtEpochMs,
                notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
                installationId = installationId,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                createdBy = actor,
                updatedBy = actor,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
        } else {
            existing.toDomain().copy(
                visitId = draft.visitId?.takeIf { it.isNotBlank() },
                diagnosisId = draft.diagnosisId?.takeIf { it.isNotBlank() },
                treatmentType = draft.treatmentType,
                status = draft.status,
                source = draft.source,
                productName = draft.productName?.trim()?.takeIf { it.isNotEmpty() },
                activeIngredient = draft.activeIngredient?.trim()?.takeIf { it.isNotEmpty() },
                dosage = draft.dosage,
                dosageUnit = draft.dosageUnit?.trim()?.takeIf { it.isNotEmpty() },
                applicationMethod = draft.applicationMethod?.trim()?.takeIf { it.isNotEmpty() },
                waterVolumeLiters = draft.waterVolumeLiters,
                targetAreaDescription = draft.targetAreaDescription?.trim()?.takeIf { it.isNotEmpty() },
                appliedByName = draft.appliedByName?.trim()?.takeIf { it.isNotEmpty() },
                costSdg = draft.costSdg,
                weatherCondition = draft.weatherCondition?.trim()?.takeIf { it.isNotEmpty() },
                plannedAtEpochMs = draft.plannedAtEpochMs,
                appliedAtEpochMs = draft.appliedAtEpochMs,
                notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
                updatedAtEpochMs = now,
                updatedBy = actor,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
        }

        database.withTransaction {
            requireNotNull(farmDao.getFarmByIdOnce(draft.farmId)) {
                "تعذر العثور على المزرعة المرتبطة بهذا العلاج"
            }

            if (existing == null) {
                treatmentDao.insertTreatment(treatment.toEntity())
            } else {
                treatmentDao.updateTreatment(treatment.toEntity())
            }

            val operation = if (existing == null) "CREATE_TREATMENT" else "UPDATE_TREATMENT"
            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "TREATMENT",
                    entityId = treatment.farmId,
                    action = operation,
                    actorName = actor,
                    actorRole = UserRole.FIELD_REPRESENTATIVE,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "treatmentId" to treatment.treatmentId,
                            "treatmentType" to treatment.treatmentType.name,
                            "status" to treatment.status.name
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "TREATMENT",
                    entityId = treatment.treatmentId,
                    operation = operation,
                    payloadJson = json.encodeToString(treatment.toSyncPayload()),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        treatment
    }

    override suspend fun addFollowUp(
        draft: TreatmentFollowUpDraft,
        representativeName: String,
        installationId: String
    ): Result<TreatmentFollowUp> = runCatching {
        require(representativeName.isNotBlank()) { "يرجى تحديد اسم المندوب الزراعي أولاً" }
        require(installationId.isNotBlank()) { "معرف التثبيت المحلي غير متوفر" }

        val treatment = requireNotNull(treatmentDao.getTreatmentByIdOnce(draft.treatmentId)) {
            "تعذر العثور على سجل العلاج المرتبط بهذه المتابعة"
        }

        val validationError = TreatmentRules.validateFollowUpDraft(
            draft = draft,
            treatmentAppliedAtEpochMs = treatment.appliedAt
        )
        require(validationError == null) { validationError ?: "بيانات المتابعة غير صالحة" }

        val now = System.currentTimeMillis()
        val actor = representativeName.trim()
        val followUp = TreatmentFollowUp(
            followUpId = UuidGenerator.generateUuidV7(now),
            farmId = draft.farmId,
            treatmentId = draft.treatmentId,
            followedUpAtEpochMs = draft.followedUpAtEpochMs,
            outcome = draft.outcome,
            symptomStatusAfter = draft.symptomStatusAfter,
            symptomSeverityAfter = draft.symptomSeverityAfter,
            observations = draft.observations.trim(),
            sideEffectsObserved = draft.sideEffectsObserved?.trim()?.takeIf { it.isNotEmpty() },
            nextFollowUpDueAtEpochMs = draft.nextFollowUpDueAtEpochMs,
            recordedByName = actor,
            installationId = installationId,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            createdBy = actor,
            updatedBy = actor,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )

        database.withTransaction {
            followUpDao.insertFollowUp(followUp.toEntity())

            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "TREATMENT_FOLLOWUP",
                    entityId = draft.farmId,
                    action = "ADD_TREATMENT_FOLLOWUP",
                    actorName = actor,
                    actorRole = UserRole.FIELD_REPRESENTATIVE,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "treatmentId" to draft.treatmentId,
                            "followUpId" to followUp.followUpId,
                            "outcome" to followUp.outcome.name
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "TREATMENT_FOLLOWUP",
                    entityId = followUp.followUpId,
                    operation = "CREATE_TREATMENT_FOLLOWUP",
                    payloadJson = json.encodeToString(followUp.toSyncPayload()),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        followUp
    }

    override suspend fun attachFollowUpPhoto(
        farmId: String,
        treatmentId: String,
        followUpId: String,
        localFilePath: String,
        compressedFilePath: String?,
        fileSizeBytes: Long,
        sha256Checksum: String,
        notes: String?,
        representativeName: String,
        installationId: String
    ): Result<FollowUpPhoto> = runCatching {
        require(representativeName.isNotBlank()) { "يرجى تحديد اسم المندوب الزراعي أولاً" }
        require(localFilePath.isNotBlank() && fileSizeBytes > 0L) { "ملف صورة المتابعة غير صالح" }

        val now = System.currentTimeMillis()
        val actor = representativeName.trim()
        val photoId = UuidGenerator.generateUuidV7(now)

        val photo = FollowUpPhoto(
            photoId = photoId,
            farmId = farmId,
            treatmentId = treatmentId,
            followUpId = followUpId,
            localFilePath = localFilePath,
            compressedFilePath = compressedFilePath,
            fileSizeBytes = fileSizeBytes,
            sha256Checksum = sha256Checksum,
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

        database.withTransaction {
            requireNotNull(followUpDao.getFollowUpByIdOnce(followUpId)) {
                "تعذر العثور على سجل المتابعة المرتبط بالصورة"
            }
            followUpPhotoDao.insertPhoto(photo.toEntity())

            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "FOLLOWUP_PHOTO",
                    entityId = farmId,
                    action = "CAPTURE_FOLLOWUP_PHOTO",
                    actorName = actor,
                    actorRole = UserRole.FIELD_REPRESENTATIVE,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "treatmentId" to treatmentId,
                            "followUpId" to followUpId,
                            "photoId" to photoId,
                            "sha256" to sha256Checksum
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "FOLLOWUP_PHOTO",
                    entityId = photoId,
                    operation = "UPLOAD_FOLLOWUP_PHOTO",
                    payloadJson = json.encodeToString(photo.toSyncPayload()),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        photo
    }
}
