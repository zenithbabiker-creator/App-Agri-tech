package sd.potato.ews.fieldapp.domain.repository

import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.domain.model.AffectedArea
import sd.potato.ews.fieldapp.domain.model.AffectedAreaDraft
import sd.potato.ews.fieldapp.domain.model.FarmBoundary
import sd.potato.ews.fieldapp.domain.model.FarmBoundaryDraft
import sd.potato.ews.fieldapp.domain.model.FarmSpatialSummary

/**
 * Provider-agnostic repository contract for farm boundaries and affected areas.
 *
 * All records are stored locally in Room (SQLite) first and enqueued in [sync_queue]
 * as GeoJSON (WGS84) payloads ready for future PostgreSQL + PostGIS sync.
 */
interface SpatialRepository {

    fun observeBoundariesForFarm(farmId: String): Flow<List<FarmBoundary>>

    fun observeAffectedAreasForFarm(farmId: String): Flow<List<AffectedArea>>

    fun observeSpatialSummaryForFarm(farmId: String): Flow<FarmSpatialSummary>

    suspend fun saveFarmBoundary(
        draft: FarmBoundaryDraft,
        representativeName: String,
        installationId: String
    ): Result<FarmBoundary>

    suspend fun saveAffectedArea(
        draft: AffectedAreaDraft,
        representativeName: String,
        installationId: String
    ): Result<AffectedArea>
}
