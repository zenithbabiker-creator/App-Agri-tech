package sd.potato.ews.fieldapp.domain.repository

import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.domain.model.AuditLogEntry
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FarmDraft
import sd.potato.ews.fieldapp.domain.model.LocalDatabaseStats
import sd.potato.ews.fieldapp.domain.model.SyncQueueItem

/**
 * Provider-agnostic repository abstraction.
 *
 * All writes persist locally first in SQLite (Room) and enqueue SyncQueue records
 * so future Phase 6 REST API / PostgreSQL + PostGIS synchronization can plug in cleanly.
 */
interface FarmRepository {

    fun observeAllFarms(searchQuery: String = "", stateFilter: String? = null): Flow<List<Farm>>

    fun observeFarmById(farmId: String): Flow<Farm?>

    fun observeAuditLogsForEntity(entityId: String): Flow<List<AuditLogEntry>>

    fun observeSyncQueueForEntity(entityId: String): Flow<List<SyncQueueItem>>

    fun observeDatabaseStats(): Flow<LocalDatabaseStats>

    suspend fun saveFarm(
        draft: FarmDraft,
        representativeName: String,
        installationId: String
    ): Result<Farm>
}
