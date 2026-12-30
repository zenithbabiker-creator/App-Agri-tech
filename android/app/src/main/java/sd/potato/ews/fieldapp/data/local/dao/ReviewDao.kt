package sd.potato.ews.fieldapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.data.local.entity.AttachmentEntity
import sd.potato.ews.fieldapp.data.local.entity.DiagnosisEntity
import sd.potato.ews.fieldapp.data.local.entity.ExpertReviewEntity
import sd.potato.ews.fieldapp.data.local.entity.ReviewRequestEntity
import sd.potato.ews.fieldapp.domain.model.SyncStatus

@Dao
interface DiagnosisDao {
    @Query("SELECT * FROM diagnoses WHERE farm_id = :farmId ORDER BY updated_at DESC")
    fun observeDiagnosesForFarm(farmId: String): Flow<List<DiagnosisEntity>>

    @Query("SELECT * FROM diagnoses WHERE visit_id = :visitId ORDER BY updated_at DESC")
    fun observeDiagnosesForVisit(visitId: String): Flow<List<DiagnosisEntity>>

    @Query("SELECT * FROM diagnoses ORDER BY updated_at DESC")
    suspend fun getAllDiagnosesOnce(): List<DiagnosisEntity>

    /**
     * SYNC-ENGINE ONLY: Ingests verified expert diagnoses pulled from the central server.
     * MUST NEVER be invoked from Field Representative UI or repositories.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFromServerSync(diagnosis: DiagnosisEntity)
}

@Dao
interface ExpertReviewDao {
    @Query("SELECT * FROM expert_reviews WHERE visit_id = :visitId ORDER BY reviewed_at DESC")
    fun observeReviewsForVisit(visitId: String): Flow<List<ExpertReviewEntity>>

    @Query("SELECT * FROM expert_reviews ORDER BY reviewed_at DESC")
    suspend fun getAllReviewsOnce(): List<ExpertReviewEntity>

    /**
     * SYNC-ENGINE ONLY: Ingests expert review workflow updates pulled from the central server.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFromServerSync(review: ExpertReviewEntity)
}

@Dao
interface ReviewRequestDao {
    @Query("SELECT * FROM review_requests ORDER BY requested_at DESC")
    fun observeAllRequests(): Flow<List<ReviewRequestEntity>>

    @Query("SELECT * FROM review_requests ORDER BY requested_at DESC")
    suspend fun getAllRequestsOnce(): List<ReviewRequestEntity>

    @Query("SELECT COUNT(*) FROM review_requests WHERE status = 'OPEN_AWAITING_REP'")
    fun observeOpenRequestsCount(): Flow<Int>

    @Query("SELECT * FROM review_requests WHERE farm_id = :farmId ORDER BY requested_at DESC")
    fun observeRequestsForFarm(farmId: String): Flow<List<ReviewRequestEntity>>

    @Query("SELECT * FROM review_requests WHERE request_id = :requestId LIMIT 1")
    fun observeRequestById(requestId: String): Flow<ReviewRequestEntity?>

    @Query("SELECT * FROM review_requests WHERE request_id = :requestId LIMIT 1")
    suspend fun getRequestByIdOnce(requestId: String): ReviewRequestEntity?

    @Update
    suspend fun updateRequest(request: ReviewRequestEntity)

    @Query("UPDATE review_requests SET sync_status = :status, updated_at = :updatedAt WHERE request_id = :requestId")
    suspend fun updateSyncStatus(requestId: String, status: SyncStatus, updatedAt: Long)

    /**
     * SYNC-ENGINE ONLY: Ingests new or updated expert requests pulled from the central server.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFromServerSync(request: ReviewRequestEntity)
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE request_id = :requestId ORDER BY captured_at DESC")
    fun observeAttachmentsForRequest(requestId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments ORDER BY captured_at DESC")
    suspend fun getAllAttachmentsOnce(): List<AttachmentEntity>

    @Query("SELECT * FROM attachments WHERE attachment_id = :attachmentId LIMIT 1")
    suspend fun getAttachmentByIdOnce(attachmentId: String): AttachmentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAttachment(attachment: AttachmentEntity)

    @Update
    suspend fun updateAttachment(attachment: AttachmentEntity)

    @Query(
        """
        UPDATE attachments
        SET upload_status = :status, updated_at = :updatedAt
        WHERE attachment_id = :attachmentId
          AND NOT (upload_status = 'UPLOADED' AND remote_file_ref IS NOT NULL AND TRIM(remote_file_ref) != '')
        """
    )
    suspend fun updateUploadStatus(attachmentId: String, status: SyncStatus, updatedAt: Long): Int
}
