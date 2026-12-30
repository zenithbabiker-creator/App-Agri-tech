package sd.potato.ews.fieldapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.data.local.entity.AuditLogEntity
import sd.potato.ews.fieldapp.data.local.entity.DeviceEntity
import sd.potato.ews.fieldapp.data.local.entity.SyncQueueEntity
import sd.potato.ews.fieldapp.domain.model.SyncStatus

@Dao
interface DeviceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(device: DeviceEntity)
}

@Dao
interface AuditLogDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAuditLog(entry: AuditLogEntity)

    @Query(
        """
        SELECT * FROM audit_log
        WHERE entity_id = :entityId
        ORDER BY created_at DESC
        """
    )
    fun observeForEntity(entityId: String): Flow<List<AuditLogEntity>>

    @Query("SELECT COUNT(*) FROM audit_log")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT * FROM audit_log ORDER BY created_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 30): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_log ORDER BY created_at DESC")
    suspend fun getAllAuditLogsOnce(): List<AuditLogEntity>
}

@Dao
interface SyncQueueDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueueItem(item: SyncQueueEntity)

    @Query(
        """
        SELECT * FROM sync_queue
        WHERE entity_id = :entityId
        ORDER BY updated_at DESC
        """
    )
    fun observeForEntity(entityId: String): Flow<List<SyncQueueEntity>>

    @Query("SELECT * FROM sync_queue WHERE queue_id = :queueId LIMIT 1")
    suspend fun getQueueItemByIdOnce(queueId: String): SyncQueueEntity?

    @Query("SELECT * FROM sync_queue ORDER BY updated_at DESC")
    fun observeAllQueueItems(): Flow<List<SyncQueueEntity>>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE sync_status = :status")
    fun observeCountByStatus(status: SyncStatus): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM sync_queue
        WHERE sync_status IN ('LOCAL_ONLY', 'PENDING_UPLOAD', 'FAILED', 'CONFLICT')
        """
    )
    fun observePendingCount(): Flow<Int>

    @Query(
        """
        SELECT * FROM sync_queue
        WHERE sync_status = 'PENDING_UPLOAD'
           OR (sync_status = 'FAILED' AND retry_count < :maxRetries)
        ORDER BY created_at ASC
        LIMIT :limit
        """
    )
    suspend fun getActionableItemsOnce(limit: Int, maxRetries: Int): List<SyncQueueEntity>

    @Query(
        """
        SELECT COUNT(*) FROM sync_queue
        WHERE sync_status = 'FAILED' AND retry_count >= :maxRetries
        """
    )
    fun observePermanentlyFailedCount(maxRetries: Int): Flow<Int>

    @Query(
        """
        SELECT * FROM sync_queue
        WHERE sync_status = 'FAILED' AND retry_count < :maxRetries
        """
    )
    suspend fun getRetryableFailedItemsOnce(maxRetries: Int): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue WHERE sync_status = 'FAILED'")
    suspend fun getFailedItemsOnce(): List<SyncQueueEntity>

    /**
     * Unconditional status update retained only for signature compatibility;
     * active sync transitions must use [claimQueueItemForUpload] or [finalizeUploadingQueueItem].
     */
    @Query(
        """
        UPDATE sync_queue
        SET sync_status = :status,
            retry_count = :retryCount,
            last_error = :lastError,
            updated_at = :updatedAt
        WHERE queue_id = :queueId
        """
    )
    suspend fun updateQueueItemStatus(
        queueId: String,
        status: SyncStatus,
        retryCount: Int,
        lastError: String?,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE sync_queue
        SET sync_status = 'UPLOADING',
            last_error = NULL,
            updated_at = :updatedAt
        WHERE queue_id = :queueId
          AND sync_status = :expectedStatus
          AND retry_count = :expectedRetryCount
          AND (
              sync_status = 'PENDING_UPLOAD'
              OR (sync_status = 'FAILED' AND retry_count < :maxRetries)
          )
        """
    )
    suspend fun claimQueueItemForUpload(
        queueId: String,
        expectedStatus: SyncStatus,
        expectedRetryCount: Int,
        maxRetries: Int,
        updatedAt: Long
    ): Int

    @Query(
        """
        UPDATE sync_queue
        SET sync_status = :newStatus,
            retry_count = :newRetryCount,
            last_error = :lastError,
            updated_at = :updatedAt
        WHERE queue_id = :queueId
          AND sync_status = 'UPLOADING'
          AND retry_count = :expectedRetryCount
        """
    )
    suspend fun finalizeUploadingQueueItem(
        queueId: String,
        expectedRetryCount: Int,
        newStatus: SyncStatus,
        newRetryCount: Int,
        lastError: String?,
        updatedAt: Long
    ): Int

    @Query(
        """
        UPDATE sync_queue
        SET sync_status = 'PENDING_UPLOAD',
            retry_count = 0,
            last_error = NULL,
            updated_at = :updatedAt
        WHERE queue_id = :queueId
          AND sync_status = 'FAILED'
          AND retry_count < :maxRetries
        """
    )
    suspend fun resetRetryableItemForManualRetry(
        queueId: String,
        maxRetries: Int,
        updatedAt: Long
    ): Int

    @Query(
        """
        UPDATE sync_queue
        SET sync_status = 'PENDING_UPLOAD',
            retry_count = 0,
            last_error = NULL,
            updated_at = :updatedAt
        WHERE queue_id = :queueId AND sync_status IN ('FAILED', 'CONFLICT')
        """
    )
    suspend fun resetConfirmedItemForManualRetry(queueId: String, updatedAt: Long): Int

    @Query(
        """
        UPDATE sync_queue
        SET sync_status = 'PENDING_UPLOAD',
            retry_count = 0,
            last_error = NULL,
            updated_at = :updatedAt
        WHERE sync_status = 'FAILED' AND retry_count < :maxRetries
        """
    )
    suspend fun resetRetryableFailedForRetry(maxRetries: Int, updatedAt: Long): Int
}
