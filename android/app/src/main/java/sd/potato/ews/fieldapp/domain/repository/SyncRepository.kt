package sd.potato.ews.fieldapp.domain.repository

import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.domain.model.SyncQueueItem
import sd.potato.ews.fieldapp.domain.model.SyncQueueSummary
import sd.potato.ews.fieldapp.domain.model.SyncRunReport

interface SyncRepository {

    fun observeAllQueueItems(): Flow<List<SyncQueueItem>>

    fun observeQueueSummary(): Flow<SyncQueueSummary>

    suspend fun runSyncOnce(): SyncRunReport

    suspend fun retryQueueItem(queueId: String)

    suspend fun retryAllFailedItems()
}
