package sd.potato.ews.fieldapp.data.repository

import android.os.Build
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import sd.potato.ews.fieldapp.core.id.UuidGenerator
import sd.potato.ews.fieldapp.data.local.AppDatabase
import sd.potato.ews.fieldapp.data.local.entity.AuditLogEntity
import sd.potato.ews.fieldapp.data.local.entity.DeviceEntity
import sd.potato.ews.fieldapp.data.local.entity.SyncQueueEntity
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.data.mapper.toEntity
import sd.potato.ews.fieldapp.data.mapper.toSyncPayload
import sd.potato.ews.fieldapp.domain.model.AuditLogEntry
import sd.potato.ews.fieldapp.domain.model.DiagnosisStatus
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FarmDraft
import sd.potato.ews.fieldapp.domain.model.FarmValidator
import sd.potato.ews.fieldapp.domain.model.LocalDatabaseStats
import sd.potato.ews.fieldapp.domain.model.SyncQueueItem
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.UserRole
import sd.potato.ews.fieldapp.domain.repository.FarmRepository

class OfflineFirstFarmRepository(
    private val database: AppDatabase,
    private val json: Json = Json { encodeDefaults = true }
) : FarmRepository {

    private val farmDao = database.farmDao()
    private val deviceDao = database.deviceDao()
    private val auditLogDao = database.auditLogDao()
    private val syncQueueDao = database.syncQueueDao()

    override fun observeAllFarms(searchQuery: String, stateFilter: String?): Flow<List<Farm>> {
        val cleanQuery = searchQuery.trim()
        val cleanState = stateFilter?.takeIf { it.isNotBlank() }
        return farmDao.observeFarms(cleanQuery, cleanState).map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun observeFarmById(farmId: String): Flow<Farm?> {
        return farmDao.observeFarmById(farmId).map { it?.toDomain() }
    }

    override fun observeAuditLogsForEntity(entityId: String): Flow<List<AuditLogEntry>> {
        return auditLogDao.observeForEntity(entityId).map { entries ->
            entries.map { it.toDomain() }
        }
    }

    override fun observeSyncQueueForEntity(entityId: String): Flow<List<SyncQueueItem>> {
        return syncQueueDao.observeForEntity(entityId).map { items ->
            items.map { it.toDomain() }
        }
    }

    override fun observeDatabaseStats(): Flow<LocalDatabaseStats> {
        return combine(
            farmDao.observeFarmsCount(),
            syncQueueDao.observePendingCount(),
            auditLogDao.observeTotalCount()
        ) { farmsCount, pendingCount, auditCount ->
            LocalDatabaseStats(
                totalFarms = farmsCount,
                pendingSyncItems = pendingCount,
                auditEntries = auditCount
            )
        }
    }

    override suspend fun saveFarm(
        draft: FarmDraft,
        representativeName: String,
        installationId: String
    ): Result<Farm> = runCatching {
        val validation = FarmValidator.validate(draft)
        require(!validation.hasErrors) {
            listOfNotNull(
                validation.farmNameError,
                validation.stateError,
                validation.localityError,
                validation.coordinatesError,
                validation.areaError
            ).joinToString(" • ")
        }
        require(representativeName.isNotBlank()) {
            "يرجى تحديد اسم المندوب الزراعي قبل حفظ السجل"
        }
        require(installationId.isNotBlank()) {
            "معرف التثبيت المحلي غير متوفر"
        }

        val now = System.currentTimeMillis()
        val lat = sd.potato.ews.fieldapp.core.util.NumericInputNormalizer.parseDoubleOrNull(draft.latitudeInput)
        val lon = sd.potato.ews.fieldapp.core.util.NumericInputNormalizer.parseDoubleOrNull(draft.longitudeInput)
        val accuracy = sd.potato.ews.fieldapp.core.util.NumericInputNormalizer.parseFloatOrNull(draft.gpsAccuracyInput)
        val areaHa = sd.potato.ews.fieldapp.core.util.NumericInputNormalizer.parseDoubleOrNull(draft.farmAreaHectaresInput)
        val cleanActor = representativeName.trim()

        val existing = draft.existingFarmId?.let { farmDao.getFarmByIdOnce(it) }

        val farm = if (existing == null) {
            val newFarmId = UuidGenerator.generateUuidV7(now)
            val shortCode = UuidGenerator.deriveShortFarmCode(newFarmId)
            Farm(
                farmId = newFarmId,
                shortCode = shortCode,
                farmNameOrCode = draft.farmNameOrCode.trim(),
                farmerNameOrIdentifier = draft.farmerNameOrIdentifier?.trim()?.takeIf { it.isNotEmpty() },
                state = draft.state.trim(),
                locality = draft.locality.trim(),
                areaName = draft.areaName.trim(),
                latitude = lat,
                longitude = lon,
                gpsAccuracyMeters = accuracy,
                locationQuality = if (lat != null && lon != null) draft.locationQuality else null,
                locationCapturedAtEpochMs = if (lat != null && lon != null) now else null,
                registeredAtEpochMs = now,
                registeredByName = cleanActor,
                farmAreaHectares = areaHa,
                boundaryGeoJson = null,
                boundarySource = draft.boundarySource,
                boundaryQuality = draft.boundaryQuality,
                plantingDateEpochMs = draft.plantingDateEpochMs,
                plantingDatePrecision = draft.plantingDatePrecision,
                plantingDateSource = draft.plantingDateSource?.trim()?.takeIf { it.isNotEmpty() },
                cropType = draft.cropType.trim().ifEmpty { "بطاطس" },
                potatoVariety = draft.potatoVariety?.trim()?.takeIf { it.isNotEmpty() },
                notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
                diagnosisSummaryStatus = DiagnosisStatus.UNEXAMINED,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                createdBy = cleanActor,
                updatedBy = cleanActor,
                syncStatus = SyncStatus.LOCAL_ONLY,
                installationId = installationId
            )
        } else {
            // Preserve immutable Farm ID, Short Code, original registration metadata, and Installation ID
            val coordsChanged = existing.latitude != lat || existing.longitude != lon
            existing.toDomain().copy(
                farmNameOrCode = draft.farmNameOrCode.trim(),
                farmerNameOrIdentifier = draft.farmerNameOrIdentifier?.trim()?.takeIf { it.isNotEmpty() },
                state = draft.state.trim(),
                locality = draft.locality.trim(),
                areaName = draft.areaName.trim(),
                latitude = lat,
                longitude = lon,
                gpsAccuracyMeters = accuracy,
                locationQuality = if (lat != null && lon != null) draft.locationQuality else null,
                locationCapturedAtEpochMs = when {
                    lat == null || lon == null -> null
                    coordsChanged -> now
                    else -> existing.locationCapturedAt
                },
                farmAreaHectares = areaHa,
                boundarySource = draft.boundarySource,
                boundaryQuality = draft.boundaryQuality,
                plantingDateEpochMs = draft.plantingDateEpochMs,
                plantingDatePrecision = draft.plantingDatePrecision,
                plantingDateSource = draft.plantingDateSource?.trim()?.takeIf { it.isNotEmpty() },
                cropType = draft.cropType.trim().ifEmpty { "بطاطس" },
                potatoVariety = draft.potatoVariety?.trim()?.takeIf { it.isNotEmpty() },
                notes = draft.notes?.trim()?.takeIf { it.isNotEmpty() },
                updatedAtEpochMs = now,
                updatedBy = cleanActor,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
        }

        database.withTransaction {
            deviceDao.upsertDevice(
                DeviceEntity(
                    installationId = installationId,
                    operatorName = cleanActor,
                    operatorRole = UserRole.FIELD_REPRESENTATIVE,
                    deviceManufacturer = Build.MANUFACTURER ?: "Unknown",
                    deviceModel = Build.MODEL ?: "Unknown",
                    androidSdkInt = Build.VERSION.SDK_INT,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                    syncStatus = SyncStatus.LOCAL_ONLY
                )
            )

            if (existing == null) {
                farmDao.insertFarm(farm.toEntity())
            } else {
                farmDao.updateFarm(farm.toEntity())
            }

            val operation = if (existing == null) "CREATE_FARM" else "UPDATE_FARM"
            val payloadJson = json.encodeToString(farm.toSyncPayload())

            auditLogDao.insertAuditLog(
                AuditLogEntity(
                    auditId = UuidGenerator.generateUuidV7(now),
                    entityType = "FARM",
                    entityId = farm.farmId,
                    action = operation,
                    actorName = cleanActor,
                    actorRole = UserRole.FIELD_REPRESENTATIVE,
                    installationId = installationId,
                    detailsJson = json.encodeToString(
                        mapOf(
                            "shortCode" to farm.shortCode,
                            "state" to farm.state
                        )
                    ),
                    createdAt = now
                )
            )

            syncQueueDao.upsertQueueItem(
                SyncQueueEntity(
                    queueId = UuidGenerator.generateUuidV7(now),
                    entityType = "FARM",
                    entityId = farm.farmId,
                    operation = operation,
                    payloadJson = payloadJson,
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    retryCount = 0,
                    lastError = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        farm
    }
}
