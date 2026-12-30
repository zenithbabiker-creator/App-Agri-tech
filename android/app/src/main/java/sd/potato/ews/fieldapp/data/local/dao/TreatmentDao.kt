package sd.potato.ews.fieldapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.data.local.entity.FollowUpPhotoEntity
import sd.potato.ews.fieldapp.data.local.entity.TreatmentEntity
import sd.potato.ews.fieldapp.data.local.entity.TreatmentFollowUpEntity
import sd.potato.ews.fieldapp.domain.model.SyncStatus

@Dao
interface TreatmentDao {
    @Query("SELECT * FROM treatments WHERE farm_id = :farmId ORDER BY COALESCE(applied_at, planned_at, created_at) DESC")
    fun observeTreatmentsForFarm(farmId: String): Flow<List<TreatmentEntity>>

    @Query("SELECT * FROM treatments WHERE visit_id = :visitId ORDER BY COALESCE(applied_at, planned_at, created_at) DESC")
    fun observeTreatmentsForVisit(visitId: String): Flow<List<TreatmentEntity>>

    @Query("SELECT * FROM treatments ORDER BY COALESCE(applied_at, planned_at, created_at) DESC")
    fun observeAllTreatments(): Flow<List<TreatmentEntity>>

    @Query("SELECT * FROM treatments ORDER BY COALESCE(applied_at, planned_at, created_at) DESC")
    suspend fun getAllTreatmentsOnce(): List<TreatmentEntity>

    @Query("SELECT * FROM treatments WHERE treatment_id = :treatmentId LIMIT 1")
    fun observeTreatmentById(treatmentId: String): Flow<TreatmentEntity?>

    @Query("SELECT * FROM treatments WHERE treatment_id = :treatmentId LIMIT 1")
    suspend fun getTreatmentByIdOnce(treatmentId: String): TreatmentEntity?

    @Query("SELECT COUNT(*) FROM treatments WHERE farm_id = :farmId")
    fun observeCountForFarm(farmId: String): Flow<Int>

    @Query("SELECT MAX(applied_at) FROM treatments WHERE farm_id = :farmId")
    fun observeLatestAppliedAtForFarm(farmId: String): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTreatment(treatment: TreatmentEntity)

    @Update
    suspend fun updateTreatment(treatment: TreatmentEntity)

    @Query("UPDATE treatments SET sync_status = :status, updated_at = :updatedAt WHERE treatment_id = :treatmentId")
    suspend fun updateSyncStatus(treatmentId: String, status: SyncStatus, updatedAt: Long)
}

@Dao
interface TreatmentFollowUpDao {
    @Query("SELECT * FROM treatment_followups WHERE treatment_id = :treatmentId ORDER BY followed_up_at DESC")
    fun observeFollowUpsForTreatment(treatmentId: String): Flow<List<TreatmentFollowUpEntity>>

    @Query("SELECT * FROM treatment_followups ORDER BY followed_up_at DESC")
    fun observeAllFollowUps(): Flow<List<TreatmentFollowUpEntity>>

    @Query("SELECT * FROM treatment_followups ORDER BY followed_up_at DESC")
    suspend fun getAllFollowUpsOnce(): List<TreatmentFollowUpEntity>

    @Query("SELECT COUNT(*) FROM treatment_followups WHERE farm_id = :farmId")
    fun observeCountForFarm(farmId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM treatment_followups WHERE next_followup_due_at IS NOT NULL AND next_followup_due_at <= :untilEpochMs")
    fun observeDueFollowUpsCount(untilEpochMs: Long): Flow<Int>

    @Query("SELECT * FROM treatment_followups WHERE followup_id = :followUpId LIMIT 1")
    suspend fun getFollowUpByIdOnce(followUpId: String): TreatmentFollowUpEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFollowUp(followUp: TreatmentFollowUpEntity)

    @Query("UPDATE treatment_followups SET sync_status = :status, updated_at = :updatedAt WHERE followup_id = :followUpId")
    suspend fun updateSyncStatus(followUpId: String, status: SyncStatus, updatedAt: Long)
}

@Dao
interface FollowUpPhotoDao {
    @Query("SELECT * FROM followup_photos WHERE treatment_id = :treatmentId ORDER BY captured_at DESC")
    fun observePhotosForTreatment(treatmentId: String): Flow<List<FollowUpPhotoEntity>>

    @Query("SELECT * FROM followup_photos ORDER BY captured_at DESC")
    suspend fun getAllPhotosOnce(): List<FollowUpPhotoEntity>

    @Query("SELECT * FROM followup_photos WHERE photo_id = :photoId LIMIT 1")
    suspend fun getPhotoByIdOnce(photoId: String): FollowUpPhotoEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPhoto(photo: FollowUpPhotoEntity)

    @Update
    suspend fun updatePhoto(photo: FollowUpPhotoEntity)

    @Query(
        """
        UPDATE followup_photos
        SET upload_status = :status, updated_at = :updatedAt
        WHERE photo_id = :photoId
          AND NOT (upload_status = 'UPLOADED' AND remote_file_ref IS NOT NULL AND TRIM(remote_file_ref) != '')
        """
    )
    suspend fun updateUploadStatus(photoId: String, status: SyncStatus, updatedAt: Long): Int
}
