package sd.potato.ews.fieldapp.data.mapper

import kotlinx.serialization.Serializable
import sd.potato.ews.fieldapp.data.local.entity.FollowUpPhotoEntity
import sd.potato.ews.fieldapp.data.local.entity.TreatmentEntity
import sd.potato.ews.fieldapp.data.local.entity.TreatmentFollowUpEntity
import sd.potato.ews.fieldapp.domain.model.FollowUpPhoto
import sd.potato.ews.fieldapp.domain.model.Treatment
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUp

@Serializable
data class TreatmentSyncPayload(
    val treatmentId: String,
    val farmId: String,
    val visitId: String?,
    val diagnosisId: String?,
    val treatmentType: String,
    val status: String,
    val source: String,
    val productName: String?,
    val activeIngredient: String?,
    val dosage: Double?,
    val dosageUnit: String?,
    val applicationMethod: String?,
    val waterVolumeLiters: Double?,
    val targetAreaDescription: String?,
    val appliedByName: String?,
    val costSdg: Double?,
    val weatherCondition: String?,
    val plannedAtEpochMs: Long?,
    val appliedAtEpochMs: Long?,
    val notes: String?,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

@Serializable
data class TreatmentFollowUpSyncPayload(
    val followUpId: String,
    val farmId: String,
    val treatmentId: String,
    val followedUpAtEpochMs: Long,
    val outcome: String,
    val symptomStatusAfter: String,
    val symptomSeverityAfter: String?,
    val observations: String,
    val sideEffectsObserved: String?,
    val nextFollowUpDueAtEpochMs: Long?,
    val recordedByName: String,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

@Serializable
data class FollowUpPhotoSyncPayload(
    val photoId: String,
    val farmId: String,
    val treatmentId: String,
    val followUpId: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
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

fun TreatmentEntity.toDomain(): Treatment = Treatment(
    treatmentId = treatmentId,
    farmId = farmId,
    visitId = visitId,
    diagnosisId = diagnosisId,
    treatmentType = treatmentType,
    status = status,
    source = source,
    productName = productName,
    activeIngredient = activeIngredient,
    dosage = dosage,
    dosageUnit = dosageUnit,
    applicationMethod = applicationMethod,
    waterVolumeLiters = waterVolumeLiters,
    targetAreaDescription = targetAreaDescription,
    appliedByName = appliedByName,
    costSdg = costSdg,
    weatherCondition = weatherCondition,
    plannedAtEpochMs = plannedAt,
    appliedAtEpochMs = appliedAt,
    notes = notes,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun Treatment.toEntity(): TreatmentEntity = TreatmentEntity(
    treatmentId = treatmentId,
    farmId = farmId,
    visitId = visitId,
    diagnosisId = diagnosisId,
    treatmentType = treatmentType,
    status = status,
    source = source,
    productName = productName,
    activeIngredient = activeIngredient,
    dosage = dosage,
    dosageUnit = dosageUnit,
    applicationMethod = applicationMethod,
    waterVolumeLiters = waterVolumeLiters,
    targetAreaDescription = targetAreaDescription,
    appliedByName = appliedByName,
    costSdg = costSdg,
    weatherCondition = weatherCondition,
    plannedAt = plannedAtEpochMs,
    appliedAt = appliedAtEpochMs,
    notes = notes,
    installationId = installationId,
    createdAt = createdAtEpochMs,
    updatedAt = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun Treatment.toSyncPayload(): TreatmentSyncPayload = TreatmentSyncPayload(
    treatmentId = treatmentId,
    farmId = farmId,
    visitId = visitId,
    diagnosisId = diagnosisId,
    treatmentType = treatmentType.name,
    status = status.name,
    source = source.name,
    productName = productName,
    activeIngredient = activeIngredient,
    dosage = dosage,
    dosageUnit = dosageUnit,
    applicationMethod = applicationMethod,
    waterVolumeLiters = waterVolumeLiters,
    targetAreaDescription = targetAreaDescription,
    appliedByName = appliedByName,
    costSdg = costSdg,
    weatherCondition = weatherCondition,
    plannedAtEpochMs = plannedAtEpochMs,
    appliedAtEpochMs = appliedAtEpochMs,
    notes = notes,
    installationId = installationId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)

fun TreatmentFollowUpEntity.toDomain(): TreatmentFollowUp = TreatmentFollowUp(
    followUpId = followUpId,
    farmId = farmId,
    treatmentId = treatmentId,
    followedUpAtEpochMs = followedUpAt,
    outcome = outcome,
    symptomStatusAfter = symptomStatusAfter,
    symptomSeverityAfter = symptomSeverityAfter,
    observations = observations,
    sideEffectsObserved = sideEffectsObserved,
    nextFollowUpDueAtEpochMs = nextFollowUpDueAt,
    recordedByName = recordedByName,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun TreatmentFollowUp.toEntity(): TreatmentFollowUpEntity = TreatmentFollowUpEntity(
    followUpId = followUpId,
    farmId = farmId,
    treatmentId = treatmentId,
    followedUpAt = followedUpAtEpochMs,
    outcome = outcome,
    symptomStatusAfter = symptomStatusAfter,
    symptomSeverityAfter = symptomSeverityAfter,
    observations = observations,
    sideEffectsObserved = sideEffectsObserved,
    nextFollowUpDueAt = nextFollowUpDueAtEpochMs,
    recordedByName = recordedByName,
    installationId = installationId,
    createdAt = createdAtEpochMs,
    updatedAt = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun TreatmentFollowUp.toSyncPayload(): TreatmentFollowUpSyncPayload = TreatmentFollowUpSyncPayload(
    followUpId = followUpId,
    farmId = farmId,
    treatmentId = treatmentId,
    followedUpAtEpochMs = followedUpAtEpochMs,
    outcome = outcome.name,
    symptomStatusAfter = symptomStatusAfter.name,
    symptomSeverityAfter = symptomSeverityAfter?.name,
    observations = observations,
    sideEffectsObserved = sideEffectsObserved,
    nextFollowUpDueAtEpochMs = nextFollowUpDueAtEpochMs,
    recordedByName = recordedByName,
    installationId = installationId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)

fun FollowUpPhotoEntity.toDomain(): FollowUpPhoto = FollowUpPhoto(
    photoId = photoId,
    farmId = farmId,
    treatmentId = treatmentId,
    followUpId = followUpId,
    localFilePath = localFilePath,
    compressedFilePath = compressedFilePath,
    fileSizeBytes = fileSizeBytes,
    sha256Checksum = sha256Checksum,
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

fun FollowUpPhoto.toEntity(): FollowUpPhotoEntity = FollowUpPhotoEntity(
    photoId = photoId,
    farmId = farmId,
    treatmentId = treatmentId,
    followUpId = followUpId,
    localFilePath = localFilePath,
    compressedFilePath = compressedFilePath,
    fileSizeBytes = fileSizeBytes,
    sha256Checksum = sha256Checksum,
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

fun FollowUpPhoto.toSyncPayload(): FollowUpPhotoSyncPayload = FollowUpPhotoSyncPayload(
    photoId = photoId,
    farmId = farmId,
    treatmentId = treatmentId,
    followUpId = followUpId,
    fileSizeBytes = fileSizeBytes,
    sha256Checksum = sha256Checksum,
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
