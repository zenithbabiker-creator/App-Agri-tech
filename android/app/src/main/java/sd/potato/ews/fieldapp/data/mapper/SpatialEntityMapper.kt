package sd.potato.ews.fieldapp.data.mapper

import kotlinx.serialization.Serializable
import sd.potato.ews.fieldapp.data.local.entity.AffectedAreaEntity
import sd.potato.ews.fieldapp.data.local.entity.FarmBoundaryEntity
import sd.potato.ews.fieldapp.domain.model.AffectedArea
import sd.potato.ews.fieldapp.domain.model.FarmBoundary

@Serializable
data class FarmBoundarySyncPayload(
    val boundaryId: String,
    val farmId: String,
    val label: String?,
    val geometryType: String,
    val geometryGeoJson: String,
    val centroidLat: Double,
    val centroidLon: Double,
    val computedAreaHectares: Double?,
    val source: String,
    val quality: String,
    val notes: String?,
    val isCurrent: Boolean,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

@Serializable
data class AffectedAreaSyncPayload(
    val areaId: String,
    val farmId: String,
    val visitId: String?,
    val areaType: String,
    val geometryType: String,
    val geometryGeoJson: String,
    val centroidLat: Double,
    val centroidLon: Double,
    val computedAreaHectares: Double?,
    val drawingQuality: String,
    val description: String?,
    val notes: String?,
    val recordedAtEpochMs: Long,
    val installationId: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String
)

fun FarmBoundaryEntity.toDomain(): FarmBoundary = FarmBoundary(
    boundaryId = boundaryId,
    farmId = farmId,
    label = label,
    geometryType = geometryType,
    geometryGeoJson = geometryGeoJson,
    centroidLat = centroidLat,
    centroidLon = centroidLon,
    computedAreaHectares = computedAreaHectares,
    source = source,
    quality = quality,
    notes = notes,
    isCurrent = isCurrent,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun FarmBoundary.toEntity(): FarmBoundaryEntity = FarmBoundaryEntity(
    boundaryId = boundaryId,
    farmId = farmId,
    label = label,
    geometryType = geometryType,
    geometryGeoJson = geometryGeoJson,
    centroidLat = centroidLat,
    centroidLon = centroidLon,
    computedAreaHectares = computedAreaHectares,
    source = source,
    quality = quality,
    notes = notes,
    isCurrent = isCurrent,
    installationId = installationId,
    createdAt = createdAtEpochMs,
    updatedAt = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun FarmBoundary.toSyncPayload(): FarmBoundarySyncPayload = FarmBoundarySyncPayload(
    boundaryId = boundaryId,
    farmId = farmId,
    label = label,
    geometryType = geometryType.name,
    geometryGeoJson = geometryGeoJson,
    centroidLat = centroidLat,
    centroidLon = centroidLon,
    computedAreaHectares = computedAreaHectares,
    source = source.name,
    quality = quality.name,
    notes = notes,
    isCurrent = isCurrent,
    installationId = installationId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)

fun AffectedAreaEntity.toDomain(): AffectedArea = AffectedArea(
    areaId = areaId,
    farmId = farmId,
    visitId = visitId,
    areaType = areaType,
    geometryType = geometryType,
    geometryGeoJson = geometryGeoJson,
    centroidLat = centroidLat,
    centroidLon = centroidLon,
    computedAreaHectares = computedAreaHectares,
    drawingQuality = drawingQuality,
    description = description,
    notes = notes,
    recordedAtEpochMs = recordedAt,
    installationId = installationId,
    createdAtEpochMs = createdAt,
    updatedAtEpochMs = updatedAt,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun AffectedArea.toEntity(): AffectedAreaEntity = AffectedAreaEntity(
    areaId = areaId,
    farmId = farmId,
    visitId = visitId,
    areaType = areaType,
    geometryType = geometryType,
    geometryGeoJson = geometryGeoJson,
    centroidLat = centroidLat,
    centroidLon = centroidLon,
    computedAreaHectares = computedAreaHectares,
    drawingQuality = drawingQuality,
    description = description,
    notes = notes,
    recordedAt = recordedAtEpochMs,
    installationId = installationId,
    createdAt = createdAtEpochMs,
    updatedAt = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy,
    syncStatus = syncStatus
)

fun AffectedArea.toSyncPayload(): AffectedAreaSyncPayload = AffectedAreaSyncPayload(
    areaId = areaId,
    farmId = farmId,
    visitId = visitId,
    areaType = areaType.name,
    geometryType = geometryType.name,
    geometryGeoJson = geometryGeoJson,
    centroidLat = centroidLat,
    centroidLon = centroidLon,
    computedAreaHectares = computedAreaHectares,
    drawingQuality = drawingQuality.name,
    description = description,
    notes = notes,
    recordedAtEpochMs = recordedAtEpochMs,
    installationId = installationId,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    createdBy = createdBy,
    updatedBy = updatedBy
)
