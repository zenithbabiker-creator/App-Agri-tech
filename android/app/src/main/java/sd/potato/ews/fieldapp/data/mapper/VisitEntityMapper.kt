package sd.potato.ews.fieldapp.data.mapper

import kotlinx.serialization.Serializable
import sd.potato.ews.fieldapp.data.local.entity.VisitEntity
import sd.potato.ews.fieldapp.data.local.entity.VisitPhotoEntity
import sd.potato.ews.fieldapp.data.local.entity.VisitSymptomEntity
import sd.potato.ews.fieldapp.domain.model.Visit
import sd.potato.ews.fieldapp.domain.model.VisitPhoto
import sd.potato.ews.fieldapp.domain.model.VisitSymptom

@Serializable
data class VisitSyncPayload(
    val visitId: String,
    val farmId: String,
    val visitedAtEpochMs: Long,
    val recordedByName: String,
    val latitude: Double?,
    val longitude: Double?,
    val gpsAccuracyMeters: Float?,
    val locationQuality: String?,
    val locationCapturedAtEpochMs: Long?,
    val growthStage: String,
    val symptomStatus: String,
    val symptomSeverity: String?,
    val firstSymptomObservedAtEpochMs: Long?,
    val notes: String?,
    val expertReviewStatus: String,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

@Serializable
data class VisitSymptomSyncPayload(
    val symptomId: String,
    val farmId: String,
    val visitId: String,
    val category: String,
    val description: String,
    val affectedPart: String?,
    val notes: String?,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

@Serializable
data class VisitPhotoSyncPayload(
    val photoId: String,
    val farmId: String,
    val visitId: String,
    val slotType: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val capturedAtEpochMs: Long,
    val latitude: Double?,
    val longitude: Double?,
    val gpsAccuracyMeters: Float?,
    val notes: String?,
    val capturedBy: String,
    val uploadStatus: String,
    val remoteFileRef: String?,
    val isActive: Boolean,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

fun VisitEntity.toDomain(): Visit = Visit(
    visitId = visitId,
    farmId = farmId,
    visitedAtEpochMs = visitedAt,
    recordedByName = recordedByName,
    latitude = latitude,
    longitude = longitude,
    gpsAccuracyMeters = gpsAccuracyMeters,
    locationQuality = locationQuality,
    locationCapturedAtEpochMs = locationCapturedAt,
    growthStage = growthStage,
    symptomStatus = symptomStatus,
    symptomSeverity = symptomSeverity,
    firstSymptomObservedAtEpochMs = firstSymptomObservedAt,
    notes = notes,
    expertReviewStatus = expertReviewStatus,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun Visit.toEntity(): VisitEntity = VisitEntity(
    visitId = visitId,
    farmId = farmId,
    visitedAt = visitedAtEpochMs,
    recordedByName = recordedByName,
    latitude = latitude,
    longitude = longitude,
    gpsAccuracyMeters = gpsAccuracyMeters,
    locationQuality = locationQuality,
    locationCapturedAt = locationCapturedAtEpochMs,
    growthStage = growthStage,
    symptomStatus = symptomStatus,
    symptomSeverity = symptomSeverity,
    firstSymptomObservedAt = firstSymptomObservedAtEpochMs,
    notes = notes,
    expertReviewStatus = expertReviewStatus,
    installationId = installationId,
    createdAt = createdAtEpochMs,
    updatedAt = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun Visit.toSyncPayload(): VisitSyncPayload = VisitSyncPayload(
    visitId = visitId,
    farmId = farmId,
    visitedAtEpochMs = visitedAtEpochMs,
    recordedByName = recordedByName,
    latitude = latitude,
    longitude = longitude,
    gpsAccuracyMeters = gpsAccuracyMeters,
    locationQuality = locationQuality?.name,
    locationCapturedAtEpochMs = locationCapturedAtEpochMs,
    growthStage = growthStage.name,
    symptomStatus = symptomStatus.name,
    symptomSeverity = symptomSeverity?.name,
    firstSymptomObservedAtEpochMs = firstSymptomObservedAtEpochMs,
    notes = notes,
    expertReviewStatus = expertReviewStatus.name,
    installationId = installationId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)

fun VisitSymptomEntity.toDomain(): VisitSymptom = VisitSymptom(
    symptomId = symptomId,
    farmId = farmId,
    visitId = visitId,
    category = category,
    description = description,
    affectedPart = affectedPart,
    notes = notes,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun VisitSymptom.toEntity(): VisitSymptomEntity = VisitSymptomEntity(
    symptomId = symptomId,
    farmId = farmId,
    visitId = visitId,
    category = category,
    description = description,
    affectedPart = affectedPart,
    notes = notes,
    installationId = installationId,
    createdAt = createdAtEpochMs,
    updatedAt = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun VisitSymptom.toSyncPayload(): VisitSymptomSyncPayload = VisitSymptomSyncPayload(
    symptomId = symptomId,
    farmId = farmId,
    visitId = visitId,
    category = category.name,
    description = description,
    affectedPart = affectedPart,
    notes = notes,
    installationId = installationId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)

fun VisitPhotoEntity.toDomain(): VisitPhoto = VisitPhoto(
    photoId = photoId,
    farmId = farmId,
    visitId = visitId,
    slotType = slotType,
    localFilePath = localFilePath,
    compressedFilePath = compressedFilePath,
    fileSizeBytes = fileSizeBytes,
    sha256Checksum = sha256Checksum,
    capturedAtEpochMs = capturedAt,
    latitude = latitude,
    longitude = longitude,
    gpsAccuracyMeters = gpsAccuracyMeters,
    notes = notes,
    capturedBy = capturedBy,
    uploadStatus = uploadStatus,
    remoteFileRef = remoteFileRef,
    isActive = isActive,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy
)

fun VisitPhoto.toEntity(): VisitPhotoEntity = VisitPhotoEntity(
    photoId = photoId,
    farmId = farmId,
    visitId = visitId,
    slotType = slotType,
    localFilePath = localFilePath,
    compressedFilePath = compressedFilePath,
    fileSizeBytes = fileSizeBytes,
    sha256Checksum = sha256Checksum,
    capturedAt = capturedAtEpochMs,
    latitude = latitude,
    longitude = longitude,
    gpsAccuracyMeters = gpsAccuracyMeters,
    notes = notes,
    capturedBy = capturedBy,
    uploadStatus = uploadStatus,
    remoteFileRef = remoteFileRef,
    isActive = isActive,
    installationId = installationId,
    createdAt = createdAtEpochMs,
    updatedAt = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)

fun VisitPhoto.toSyncPayload(): VisitPhotoSyncPayload = VisitPhotoSyncPayload(
    photoId = photoId,
    farmId = farmId,
    visitId = visitId,
    slotType = slotType.name,
    fileSizeBytes = fileSizeBytes,
    sha256Checksum = sha256Checksum,
    capturedAtEpochMs = capturedAtEpochMs,
    latitude = latitude,
    longitude = longitude,
    gpsAccuracyMeters = gpsAccuracyMeters,
    notes = notes,
    capturedBy = capturedBy,
    uploadStatus = uploadStatus.name,
    remoteFileRef = remoteFileRef,
    isActive = isActive,
    installationId = installationId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)
