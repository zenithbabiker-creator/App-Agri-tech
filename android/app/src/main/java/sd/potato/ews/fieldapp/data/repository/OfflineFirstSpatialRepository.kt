package sd.potato.ews.fieldapp.data.repository

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import sd.potato.ews.fieldapp.core.geo.GeoJsonCodec
import sd.potato.ews.fieldapp.core.id.UuidGenerator
import sd.potato.ews.fieldapp.data.local.AppDatabase
import sd.potato.ews.fieldapp.data.local.entity.AuditLogEntity
import sd.potato.ews.fieldapp.data.local.entity.SyncQueueEntity
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.data.mapper.toEntity
import sd.potato.ews.fieldapp.data.mapper.toSyncPayload
import sd.potato.ews.fieldapp.domain.model.AffectedArea
import sd.potato.ews.fieldapp.domain.model.AffectedAreaDraft
import sd.potato.ews.fieldapp.domain.model.FarmBoundary
import sd.potato.ews.fieldapp.domain.model.FarmBoundaryDraft
import sd.potato.ews.fieldapp.domain.model.FarmSpatialSummary
import sd.potato.ews.fieldapp.domain.model.GeometryType
import sd.potato.ews.fieldapp.domain.model.SpatialValidator
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.UserRole
import sd.potato.ews.fieldapp.domain.repository.SpatialRepository

/**
 * Offline-first repository for farm boundaries and affected areas.
 *
 * Strictly append-only for historical timelines: saving a new boundary or affected area
 * never overwrites earlier geometries, preserving full spatiotemporal history for future AI/GIS work.
 */
class OfflineFirstSpatialRepository(
    private val database: AppDatabase,
    private val json: Json = Json { encodeDefaults = true }
) : SpatialRepository {

    private val farmDao = database.farmDao()
    private val boundaryDao = database.farmBoundaryDao()
    private val affectedAreaDao = database.affectedAreaDao()
    private val auditLogDao = database.auditLogDao()
    private val syncQueueDao = database.syncQueueDao()

    override fun observeBoundariesForFarm(farmId: String): Flow<List<FarmBoundary>> {
        return boundaryDao.observeBoundariesForFarm(farmId).map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun observeAffectedAreasForFarm(farmId: String): Flow<List<AffectedArea>> {
        return affectedAreaDao.observeAffectedAreasForFarm(farmId).map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun observeSpatialSummaryForFarm(farmId: String): Flow<FarmSpatialSummary> {
        return combine(
            boundaryDao.observeCountForFarm(farmId),
            affectedAreaDao.observeCountForFarm(farmId),
            boundaryDao.observeLatestAreaForFarm(farmId)
        ) { boundaryCount, areaCount, latestArea ->
            FarmSpatialSummary(
                boundaryCount = boundaryCount,
                affectedAreaCount = areaCount,
                latestBoundaryAreaHectares = latestArea
            )
        }
    }

    override suspend fun saveFarmBoundary(
        draft: FarmBoundaryDraft,
        representativeName: String,
        installationId: String
    ): Result<FarmBoundary> = runCatching {
        val validationError = SpatialValidator.validateVertices(draft.geometryType, draft.vertices)
        require(validationError == null) { validationError ?: "بيانات الحدود غير صالحة" }
        require(representativeName.isNotBlank()) { "يرجى تحديد اسم المندوب قبل الحفظ" }
        require(installationId.isNotBlank()) { "معرف التثبيت غير متوفر" }

        val now = System.currentTimeMillis()
        val actor = representativeName.trim()
        val boundaryId = UuidGenerator.generateUuidV7(now)
        val geoJson = GeoJsonCodec.encodeGeometry(draft.geometryType, draft.vertices)
        val centroid = GeoJsonCodec.computeCentroid(draft.vertices)
        val areaHa = if (draft.geometryType == GeometryType.POLYGON) {
            GeoJsonCodec.computePolygonAreaHectares(draft.vertices)
        } else null

        val boundary = FarmBoundary(
            boundaryId = boundaryId,
            farmId = draft.farmId,
            label = draft.label?.trim()?.takeIf { it.isNotEmpty() },
            geometryType = draft.geometryType,
            geometryGeoJson = geoJson,
            centroidLat = centroid.latitude,
            centroidLon = centroid.longitude,
            computedAreaHectares = areaHa,
            source = draft.source,
            quality = draft.quality,
            notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
            isCurrent = true,
            installationId = installationId,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            createdBy = actor,
            updatedBy = actor,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )

        database.withTransaction {
            val farm = requireNotNull(farmDao.getFarmByIdOnce(draft.farmId)) {
                "تعذر العثور على المزرعة المرتبطة بهذه الحدود"
            }

            boundaryDao.insertBoundary(boundary.toEntity())

            // Update farm summary metadata without altering Farm ID or overwriting previous boundary history rows
            val updatedFarm = if (draft.updateFarmPrimaryLocation || farm.latitude == null || farm.longitude == null) {
                farm.copy(
                    latitude = centroid.latitude,
                    longitude = centroid.longitude,
                    gpsAccuracyMeters = draft.vertices.firstOrNull()?.accuracyMeters ?: farm.gpsAccuracyMeters,
                    locationQuality = draft.quality,
                    locationCapturedAt = now,
                    boundaryGeoJson = geoJson,
                    boundarySource = draft.source,
                    boundaryQuality = draft.quality,
                    farmAreaHectares = areaHa ?: farm.farmAreaHectares,
                    updatedAt = now,
                    updatedBy = actor,
                    syncStatus = SyncStatus.PENDING_UPLOAD
                )
            } else {
                farm.copy(
                    boundaryGeoJson = geoJson,
                    boundarySource = draft.source,
                    boundaryQuality = draft.quality,
                    farmAreaHectares = areaHa ?: farm.farmAreaHectares,
                    updatedAt = now,
                    updatedBy = actor,
                    syncStatus = SyncStatus.PENDING_UPLOAD
                )
            }
            farmDao.updateFarm(updatedFarm)

            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "FARM_BOUNDARY",
                    entityId = draft.farmId,
                    action = "CREATE_BOUNDARY",
                    actorName = actor,
                    actorRole = UserRole.FIELD_REPRESENTATIVE,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "boundaryId" to boundaryId,
                            "geometryType" to draft.geometryType.name,
                            "source" to draft.source.name,
                            "quality" to draft.quality.name
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "FARM_BOUNDARY",
                    entityId = boundaryId,
                    operation = "CREATE_FARM_BOUNDARY",
                    payloadJson = json.encodeToString(boundary.toSyncPayload()),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        boundary
    }

    override suspend fun saveAffectedArea(
        draft: AffectedAreaDraft,
        representativeName: String,
        installationId: String
    ): Result<AffectedArea> = runCatching {
        val validationError = SpatialValidator.validateVertices(draft.geometryType, draft.vertices)
        require(validationError == null) { validationError ?: "بيانات منطقة الإصابة غير صالحة" }
        require(representativeName.isNotBlank()) { "يرجى تحديد اسم المندوب قبل الحفظ" }
        require(installationId.isNotBlank()) { "معرف التثبيت غير متوفر" }

        val now = System.currentTimeMillis()
        val actor = representativeName.trim()
        val areaId = UuidGenerator.generateUuidV7(now)
        val geoJson = GeoJsonCodec.encodeGeometry(draft.geometryType, draft.vertices)
        val centroid = GeoJsonCodec.computeCentroid(draft.vertices)
        val areaHa = if (draft.geometryType == GeometryType.POLYGON) {
            GeoJsonCodec.computePolygonAreaHectares(draft.vertices)
        } else null

        val area = AffectedArea(
            areaId = areaId,
            farmId = draft.farmId,
            visitId = draft.visitId,
            areaType = draft.areaType,
            geometryType = draft.geometryType,
            geometryGeoJson = geoJson,
            centroidLat = centroid.latitude,
            centroidLon = centroid.longitude,
            computedAreaHectares = areaHa,
            drawingQuality = draft.drawingQuality,
            description = draft.description?.trim()?.takeIf { it.isNotEmpty() },
            notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
            recordedAtEpochMs = now,
            installationId = installationId,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            createdBy = actor,
            updatedBy = actor,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )

        database.withTransaction {
            requireNotNull(farmDao.getFarmByIdOnce(draft.farmId)) {
                "تعذر العثور على المزرعة المرتبطة بمنطقة الإصابة"
            }

            affectedAreaDao.insertAffectedArea(area.toEntity())

            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "AFFECTED_AREA",
                    entityId = draft.farmId,
                    action = "CREATE_AFFECTED_AREA",
                    actorName = actor,
                    actorRole = UserRole.FIELD_REPRESENTATIVE,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "areaId" to areaId,
                            "areaType" to draft.areaType.name,
                            "geometryType" to draft.geometryType.name,
                            "drawingQuality" to draft.drawingQuality.name
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "AFFECTED_AREA",
                    entityId = areaId,
                    operation = "CREATE_AFFECTED_AREA",
                    payloadJson = json.encodeToString(area.toSyncPayload()),
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        area
    }
}
