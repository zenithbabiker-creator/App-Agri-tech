package sd.potato.ews.fieldapp.data.mapper

import kotlinx.serialization.Serializable
import sd.potato.ews.fieldapp.data.local.entity.AuditLogEntity
import sd.potato.ews.fieldapp.data.local.entity.FarmEntity
import sd.potato.ews.fieldapp.data.local.entity.SyncQueueEntity
import sd.potato.ews.fieldapp.domain.model.AuditLogEntry
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.SyncQueueItem

@Serializable
data class FarmSyncPayload(
    val farmId: String,
    val shortCode: String,
    val farmNameOrCode: String,
    val farmerNameOrIdentifier: String?,
    val state: String,
    val locality: String,
    val areaName: String,
    val latitude: Double?,
    val longitude: Double?,
    val gpsAccuracyMeters: Float?,
    val locationQuality: String?,
    val locationCapturedAtEpochMs: Long?,
    val registeredAtEpochMs: Long,
    val registeredByName: String,
    val farmAreaHectares: Double?,
    val boundaryGeoJson: String?,
    val boundarySource: String?,
    val boundaryQuality: String?,
    val plantingDateEpochMs: Long?,
    val plantingDatePrecision: String?,
    val plantingDateSource: String?,
    val cropType: String,
    val potatoVariety: String?,
    val notes: String?,
    val diagnosisSummaryStatus: String,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

fun FarmEntity.toDomain(): Farm = Farm(
    farmId = farmId,
    shortCode = shortCode,
    farmNameOrCode = farmNameOrCode,
    farmerNameOrIdentifier = farmerNameOrIdentifier,
    state = state,
    locality = locality,
    areaName = areaName,
    latitude = latitude,
    longitude = longitude,
    gpsAccuracyMeters = gpsAccuracyMeters,
    locationQuality = locationQuality,
    locationCapturedAtEpochMs = locationCapturedAtEpochMs,
    registeredAtEpochMs = registeredAt,
    registeredByName = registeredByName,
    farmAreaHectares = farmAreaHectares,
    boundaryGeoJson = boundaryGeoJson,
    boundarySource = boundarySource,
    boundaryQuality = boundaryQuality,
    plantingDateEpochMs = plantingDate,
    plantingDatePrecision = plantingDatePrecision,
    plantingDateSource = plantingDateSource,
    cropType = cropType,
    potatoVariety = potatoVariety,
    notes = notes,
    diagnosisSummaryStatus = diagnosisSummaryStatus,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus,
    installationId = installationId
)

fun Farm.toEntity(): FarmEntity = FarmEntity(
    farmId = farmId,
    shortCode = shortCode,
    farmNameOrCode = farmNameOrCode,
    farmerNameOrIdentifier = farmerNameOrIdentifier,
    state = state,
    locality = locality,
    areaName = areaName,
    latitude = latitude,
    longitude = longitude,
    gpsAccuracyMeters = gpsAccuracyMeters,
    locationQuality = locationQuality,
    locationCapturedAt = locationCapturedAtEpochMs,
    registeredAt = registeredAtEpochMs,
    registeredByName = registeredByName,
    farmAreaHectares = farmAreaHectares,
    boundaryGeoJson = boundaryGeoJson,
    boundarySource = boundarySource,
    boundaryQuality = boundaryQuality,
    plantingDate = plantingDateEpochMs,
    plantingDatePrecision = plantingDatePrecision,
    plantingDateSource = plantingDateSource,
    cropType = cropType,
    potatoVariety = potatoVariety,
    notes = notes,
    diagnosisSummaryStatus = diagnosisSummaryStatus,
    installationId = installationId,
    createdAt = createdAtEpochMs,
    updatedAt = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun Farm.toSyncPayload(): FarmSyncPayload = FarmSyncPayload(
    farmId = farmId,
    shortCode = shortCode,
    farmNameOrCode = farmNameOrCode,
    farmerNameOrIdentifier = farmerNameOrIdentifier,
    state = state,
    locality = locality,
    areaName = areaName,
    latitude = latitude,
    longitude = longitude,
    gpsAccuracyMeters = gpsAccuracyMeters,
    locationQuality = locationQuality?.name,
    locationCapturedAtEpochMs = locationCapturedAtEpochMs,
    registeredAtEpochMs = registeredAtEpochMs,
    registeredByName = registeredByName,
    farmAreaHectares = farmAreaHectares,
    boundaryGeoJson = boundaryGeoJson,
    boundarySource = boundarySource?.name,
    boundaryQuality = boundaryQuality?.name,
    plantingDateEpochMs = plantingDateEpochMs,
    plantingDatePrecision = plantingDatePrecision?.name,
    plantingDateSource = plantingDateSource,
    cropType = cropType,
    potatoVariety = potatoVariety,
    notes = notes,
    diagnosisSummaryStatus = diagnosisSummaryStatus.name,
    installationId = installationId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)

fun AuditLogEntity.toDomain(): AuditLogEntry = AuditLogEntry(
    auditId = auditId,
    entityType = entityType,
    entityId = entityId,
    action = action,
    actorName = actorName,
    actorRole = actorRole,
    installationId = installationId,
    detailsJson = detailsJson,
    createdAtEpochMs = createdAt
)

fun SyncQueueEntity.toDomain(): SyncQueueItem = SyncQueueItem(
    queueId = queueId,
    entityType = entityType,
    entityId = entityId,
    operation = operation,
    syncStatus = syncStatus,
    retryCount = retryCount,
    lastError = lastError,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt
)
